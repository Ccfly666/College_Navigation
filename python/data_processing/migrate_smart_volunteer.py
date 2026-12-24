"""Add smart-volunteer tables and sourced classification. No historical rows are changed."""
from pathlib import Path
import argparse, json, re, hashlib
import pymupdf

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect, ROOT

SOURCES = {
    "undergraduate-2025.pdf": "https://www.moe.gov.cn/srcsite/A08/moe_1034/s4930/202504/W020250422312780837078.pdf",
    "vocational-2021.pdf": "https://rcjlzx.hrss.zhumadian.gov.cn/upload/20250221111318291.pdf",
}
VERSION = "catalog-2025-rule-v1"

def normalize(value):
    return re.sub(r"[\s·•]", "", re.split(r"[（(]", value)[0])

def catalog():
    names, categories = {}, {}
    for file, url in SOURCES.items():
        document = pymupdf.open(ROOT / "data/smart_volunteer" / file)
        lines = [line.strip() for page in document for line in page.get_text().splitlines() if line.strip()]
        current = None
        for i, line in enumerate(lines):
            match = re.fullmatch(r"(\d{4})\s*(.*类)", line)
            if match:
                current = match[2]
                categories[current] = url
            elif re.fullmatch(r"\d{4}", line) and i+1<len(lines) and lines[i+1].endswith("类"):
                current = lines[i+1]
                categories[current] = url
            if re.fullmatch(r"\d{6}[A-Z]*", line) and i+1<len(lines) and current:
                name = normalize(lines[i+1])
                if name and not name.isdigit():
                    names[name] = (current,url)
    return names, categories

def interest(category):
    # Educational rule mapping, not a validated professional suitability model.
    rules = [
        ("会计|财务|审计|统计", "CI"),
        ("教育|心理|社会工作|护理|康复|健康|医学|临床|口腔|中医|公共卫生", "SI"),
        ("艺术|设计|音乐|美术|戏剧|影视|舞蹈|建筑|新闻|传播|语言|文学", "AS"),
        ("工商|管理|经济|金融|贸易|商务|旅游|营销|物流", "EC"),
        ("计算机|数学|物理|化学|生物|地理|天文|科学|电子|信息", "IR"),
        ("机械|电气|自动化|土木|工程|装备|技术|交通|能源|材料|农业|林业", "RI"),
        ("法学|法律|公安|政治", "SE"),
    ]
    return next((codes for pattern,codes in rules if re.search(pattern,category)), "")

def main():
    args=argparse.ArgumentParser()
    args.add_argument("--database", default="college_navigation")
    args.add_argument("--apply", action="store_true")
    config=args.parse_args()
    names,categories=catalog()
    connection=connect(database=config.database)
    try:
        with connection.cursor() as cursor:
            cursor.execute("SELECT DISTINCT m.id,m.major_name FROM major m JOIN gaokao_admission a ON a.major_id=m.id AND a.data_year=2025")
            majors=cursor.fetchall()
            rows=[]
            for major in majors:
                name=normalize(major["major_name"])
                found=names.get(name)
                method="精确专业名"
                if not found and name in categories:
                    found=(name,categories[name])
                    method="精确专业大类"
                if not found:
                    matches=[n for n in names if len(n)>=4 and name.startswith(n)]
                    if matches:
                        matched=max(matches,key=len)
                        found=names[matched]
                        method="标准名称前缀："+matched
                category,url=found if found else (None,"未映射，不推断")
                if found: url+="#"+method
                rows.append((major["id"],category,interest(category or ""),json.dumps([name],ensure_ascii=False),url,VERSION))
            print(json.dumps({"catalogMajors":len(names),"records":len(rows),"classified":sum(r[1]!=None for r in rows),"unmapped":[m["major_name"] for m,r in zip(majors,rows) if not r[1]]},ensure_ascii=False))
            audit={"database":config.database,"mappingVersion":VERSION,"classified":sum(r[1]!=None for r in rows),"total":len(rows),"unmapped":[m["major_name"] for m,r in zip(majors,rows) if not r[1]],"sources":[{"url":url,"sha256":hashlib.sha256((ROOT/"data/smart_volunteer"/file).read_bytes()).hexdigest()} for file,url in SOURCES.items()]}
            (ROOT/"data/smart_volunteer/mapping-audit.json").write_text(json.dumps(audit,ensure_ascii=False,indent=2),encoding="utf8")
            seed_sql="INSERT INTO major_interest_mapping(major_id,category,interest_codes,aliases,basis,mapping_version) VALUES(%s,%s,%s,%s,%s,%s) ON DUPLICATE KEY UPDATE category=VALUES(category),interest_codes=VALUES(interest_codes),aliases=VALUES(aliases),basis=VALUES(basis),mapping_version=VALUES(mapping_version)"
            (ROOT/"data/smart_volunteer/major-mapping-seed.sql").write_text("\n".join(cursor.mogrify(seed_sql,row)+";" for row in rows),encoding="utf8")
            if config.apply:
                migration=(ROOT/"database/migration/V20261221_07__smart_volunteer.sql").read_text(encoding="utf8")
                for sql in migration.split(";"):
                    if sql.strip(): cursor.execute(sql)
                cursor.executemany("INSERT INTO major_interest_mapping(major_id,category,interest_codes,aliases,basis,mapping_version) VALUES(%s,%s,%s,%s,%s,%s) ON DUPLICATE KEY UPDATE category=VALUES(category),interest_codes=VALUES(interest_codes),aliases=VALUES(aliases),basis=VALUES(basis),mapping_version=VALUES(mapping_version)",rows)
                connection.commit()
    finally:
        connection.close()

if __name__=="__main__":
    main()
