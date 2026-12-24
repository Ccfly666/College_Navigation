"""Repeat the stored JDBC SQL benchmark against the isolated stage, not production.
Requires an existing runtime/output/sql-benchmark-cases.tsv and unindexed admission_clean_baseline copy.
"""
import argparse,pathlib,xml.etree.ElementTree as ET,subprocess,os,tempfile
root=pathlib.Path(__file__).resolve().parents[2];parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--database',required=True);args=parser.parse_args()
if not args.database.startswith('college_navigation_stage_'):raise SystemExit('Use an isolated benchmark stage database')
report=ET.parse(root/'target/surefire-reports/TEST-com.lyh.collegenavigation.BackendMigrationTest.xml').getroot();cp=next(x.attrib['value'] for x in report.find('properties') if x.attrib['name']=='java.class.path');driver=next(x for x in cp.split(os.pathsep) if 'mysql-connector' in x and x.endswith('.jar'))
with tempfile.TemporaryDirectory(prefix='college-sql-bench-') as tmp:
 subprocess.run(['javac','-encoding','UTF-8','-d',tmp,str(root/'scripts/benchmarks/SqlBenchmark.java')],check=True)
 subprocess.run(['java','-cp',tmp+os.pathsep+driver,'SqlBenchmark',args.database,'runtime/output/sql-benchmark-cases.tsv','runtime/output/sql-benchmark-results.json'],cwd=root,check=True)
