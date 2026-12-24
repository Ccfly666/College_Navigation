"""Verify the handoff on staging, or run a policy-only smoke check on local production."""
import argparse
from getpass import getpass
import os
import re
from uuid import uuid4

from evaluate_volunteer_agent import Client

QUESTION = "贵州省 2025 年普通类本科批可以填多少个志愿？"
OFFICIAL = "https://www.gyzkzx.cn/html/2025-06/26/content_938424.htm"
CLAUSE = re.compile(r"(?m)^\d+\.本科批。[^\n]*设置\s*96\s*个专业（类）平行志愿")


def cited_quota(message):
    answer = message.get("content", "")
    sources = message.get("artifacts", {}).get("sources", [])
    # A card alone isn't a citation; the answer must link the number to the exact clause.
    evidence = {str(s["number"]): s for s in sources if s.get("sourceUrl") == OFFICIAL
                and s.get("year") == 2025 and CLAUSE.search(s.get("content", ""))}
    match = re.search(r"(?<!\d)96\s*(?:个\s*)?专业[（(]类[）)]平行志愿\s*[。．]?\s*\[(\d+)\]", answer.replace("**", ""))
    assert evidence, "Official undergraduate quota clause did not reach the answer"
    assert match and match[1] in evidence, f"Quota missing or incorrectly cited: {answer}"
    print(f"policy: {answer} | [{match[1]}] -> {evidence[match[1]]['id']} {OFFICIAL}", flush=True)


def ask(client, path, question, tool):
    message, trace, error, elapsed = client.ask(path, question)
    assert not error, f"{tool}: {error}"
    assert any(t["tool"] == tool and t["status"] == "done" for t in trace), (tool, trace, message.get("content"))
    print(f"{tool}: completed in {elapsed:.2f}s", flush=True)
    return message


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="http://127.0.0.1:18096")
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--staging", action="store_true", help="Confirm that the instance uses an isolated staging database")
    mode.add_argument("--local-production", action="store_true", help="Allow only the policy smoke check on 127.0.0.1:8080")
    parser.add_argument("--policy-only", action="store_true")
    args = parser.parse_args()
    if not re.fullmatch(r"http://127\.0\.0\.1:[0-9]+", args.base):
        parser.error("Use a loopback instance")
    if args.local_production and (not args.policy_only or args.base != "http://127.0.0.1:8080"):
        parser.error("Local production requires --policy-only --base http://127.0.0.1:8080")
    if args.staging and args.base == "http://127.0.0.1:8080":
        parser.error("The full regression must not run on the local production port")
    password = os.environ.get("COLLEGE_DEMO_PASSWORD") or getpass("Demo user password: ")
    owner = Client(args.base, "demo_med", password)
    other = None if args.policy_only else Client(args.base, "demo_law", password)
    status = owner.obj("GET", "/api/agent/status")
    assert status["configured"] and status["model"] == "glm-4-flash-250414", status
    print(f"live provider: {status['model']}; index: {status['knowledge']}", flush=True)
    plans, memories = "/api/smart/plans", "/api/agent/memories"
    session = owner.session()
    saved_id = memory_id = None
    try:
        cited_quota(ask(owner, session, QUESTION, "searchKnowledge"))
        if args.policy_only:
            return
        before = owner.obj("GET", plans)
        msg = ask(owner, session, "按我的档案生成6项志愿，优先临床医学，只生成预览。", "recommendVolunteers")
        initial = msg["artifacts"]["preview"]["items"]
        assert msg["preview_id"] and 0 < len(initial) <= 6 and all(x["year"] == 2025 for x in initial)
        assert owner.obj("GET", plans) == before, "A preview implicitly saved a plan"
        follow = ask(owner, session, "锁定刚才方案的第一项，不重新推荐，不要保存。", "lockCurrentPreview")
        items = follow["artifacts"]["preview"]["items"]
        assert [x["id"] for x in items] == [x["id"] for x in initial] and items[0]["locked"], (len(initial), len(items), follow["artifacts"]["preview"]["notices"])
        assert owner.obj("GET", plans) == before
        confirm = f"{session}/preview/{follow['preview_id']}/confirm"
        assert other.request("GET", session + "/messages").status_code == 404
        assert other.request("POST", confirm, json={"confirmed": True}).status_code == 404
        assert owner.request("POST", confirm, json={"confirmed": False}).status_code == 400
        assert owner.obj("GET", plans) == before, "Rejected confirmation wrote a plan"
        saved = owner.obj("POST", confirm, json={"confirmed": True, "name": "Agent handoff QA " + uuid4().hex[:10]})
        saved_id = saved["id"]
        replay = owner.obj("POST", confirm, json={"confirmed": True})
        detail_path = f"{plans}/{saved_id}"
        detail = owner.obj("GET", detail_path)
        assert replay["alreadySaved"] and replay["id"] == saved_id
        assert len(owner.obj("GET", plans)) == len(before) + 1
        assert [x["id"] for x in detail["snapshot"]["items"]] == [x["id"] for x in items]
        assert other.request("GET", detail_path).status_code == 404
        assert other.request("PATCH", detail_path, json={"name": "QA forbidden", "version": detail["version"]}).status_code == 409
        assert other.request("DELETE", detail_path, params={"version": detail["version"]}).status_code == 409
        assert owner.obj("GET", detail_path) == detail
        print("plan: read-only preview, same-session lock, explicit save, idempotency, cross-account access denied", flush=True)

        existing = owner.obj("GET", memories)
        # Do not replace or remove any pre-existing preference, even in staging.
        assert not any(x["dimension"] == "city" and x["mode"] == "prefer" for x in existing), "Demo already has a city/prefer memory; use a clean staging fixture"
        msg = ask(owner, session, "请长期记住：成都（城市）是我的软偏好，优先考虑，但不是必须，也不排除其他城市。先展示记忆预览，我会点击确认。", "proposeMemory")
        preview = msg["artifacts"]["memory"]
        assert (preview["dimension"], preview["mode"]) == ("city", "prefer") and len(preview["values"]) == 1 and preview["values"][0] in {"成都", "成都市"}, preview
        assert owner.obj("GET", memories) == existing
        url = f"{session}/memory/{msg['id']}"
        assert other.request("POST", url, json={"confirmed": True}).status_code == 404
        assert owner.request("POST", url, json={"confirmed": False}).status_code == 400
        assert owner.obj("GET", memories) == existing
        owner.obj("POST", url, json={"confirmed": True})
        new = [x for x in owner.obj("GET", memories) if x["id"] not in {old["id"] for old in existing}]
        assert len(new) == 1
        memory_id = new[0]["id"]
        assert new[0]["values"] == preview["values"] and all(x["id"] != memory_id for x in other.obj("GET", memories))
        assert other.request("DELETE", f"{memories}/{memory_id}").status_code == 404
        print("memory: preview, explicit confirmation, owner isolation", flush=True)
    finally:
        try:
            if memory_id is not None:
                owner.obj("DELETE", f"{memories}/{memory_id}")
                assert all(x["id"] != memory_id for x in owner.obj("GET", memories))
        finally:
            try:
                if saved_id is not None:
                    path = f"{plans}/{saved_id}"
                    owner.obj("DELETE", path, params={"version": owner.obj("GET", path)["version"]})
            finally:
                owner.obj("DELETE", session)
        print("temporary smoke-test data cleaned up", flush=True)


if __name__ == "__main__":
    main()
