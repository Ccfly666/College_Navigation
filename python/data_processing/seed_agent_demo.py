"""Seed explicitly labeled Agent conversations and preferences for the five local demos."""
import argparse
import json
from uuid import NAMESPACE_URL, uuid5


import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect

PERSONAS = {
    "cc": ("计算机", "只考虑公办本科，成都和重庆优先", "city", "prefer", ["成都", "重庆"]),
    "demo_med": ("医学", "先看有物理化学要求的临床方向", "ownership", "must", ["公办"]),
    "demo_law": ("法学", "想比较法学方向和历史类录取数据", "category", "prefer", ["法学类"]),
    "demo_biz": ("财经", "考虑财经专业，院校地区可以适当放宽", "category", "prefer", ["金融学类"]),
    "demo_skill": ("应用技术", "更看重实践技能和西南地区的公办院校", "province", "prefer", ["贵州", "重庆"]),
}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--database", default="college_navigation")
    args = parser.parse_args()
    counts = {"sessions": 0, "messages": 0, "memories": 0}
    db = connect(database=args.database)
    try:
        with db.cursor() as c:
            for account, (topic, question, dimension, mode, values) in PERSONAS.items():
                c.execute("SELECT 1 FROM user WHERE username=%s", (account,))
                if c.fetchone() is None:
                    continue
                c.execute("SELECT COUNT(*) n FROM ai_user_memory WHERE owner=%s AND dimension_name=%s", (account, dimension))
                if c.fetchone()["n"] == 0:
                    counts["memories"] += c.execute(
                        "INSERT IGNORE INTO ai_user_memory(owner,dimension_name,preference_mode,preference_json,demo) VALUES(%s,%s,%s,%s,TRUE)",
                        (account, dimension, mode, json.dumps(values, ensure_ascii=False)))
                sid = str(uuid5(NAMESPACE_URL, "college-agent-demo/2025/" + account))
                rid = str(uuid5(NAMESPACE_URL, "college-agent-demo/2025/turn1/" + account))
                created = c.execute("INSERT IGNORE INTO ai_session(id,owner,title,demo) VALUES(%s,%s,%s,TRUE)",
                                    (sid, account, "演示 · " + topic + "方向"))
                counts["sessions"] += created
                if created:
                    counts["messages"] += c.executemany(
                        "INSERT INTO ai_message(session_id,request_id,role,content) VALUES(%s,%s,%s,%s)",
                        [(sid, rid, "user", "（演示测试资料）" + question),
                         (sid, rid, "assistant", "这是预置的演示起点。你可以继续提问，系统会用当前档案和 2025 年真实录取记录重新计算。")])
        db.commit()
    finally:
        db.close()
    print(counts)

if __name__ == "__main__":
    main()
