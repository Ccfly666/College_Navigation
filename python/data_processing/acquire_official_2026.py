"""Targeted 2026 official subject-level supplement, <=50 MiB, sequential and cached.
No login, signatures, WAF bypass, large dataset clone or fabricated missing fields.
"""
import io,re,urllib.parse
import openpyxl,pymupdf

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from supplement_common import Collector,PROVINCES,rows,soup

PRIORITY=['吉林','江西','重庆','贵州','四川','广东','河南','河北','山西','青海']

def get(c,url,name,limit=1_000_000):
    try:return c.fetch(url,name,limit)
    except Exception as exc:c.issues.append({'url':url,'reason':type(exc).__name__+': '+str(exc)});return None,None

def track(req):return 'PHYSICS' if '物理' in req else 'HISTORY' if '历史' in req else ''

def main():
    c=Collector('2026',50*1024*1024)
    # One official workbook, professionally scoped sheets and real merged header cells.
    url='https://zs.njupt.edu.cn/_upload/article/files/e5/33/28b7f96a4937a2fee78a944b71a4/1aaba4ce-f6bb-47b4-8491-229867620553.xlsx'
    raw,src=get(c,url,'njupt-2026.xlsx')
    if raw:
        book=openpyxl.load_workbook(io.BytesIO(raw),data_only=True)
        for sheet in book:
            if sheet.title not in PROVINCES:continue
            if '2026年各专业录取' not in str(sheet.cell(1,1).value):continue
            values={(cell.row,cell.column):cell.value for line in sheet for cell in line}
            for merged in sheet.merged_cells.ranges:
                value=sheet.cell(merged.min_row,merged.min_col).value
                for rr in range(merged.min_row,merged.max_row+1):
                    for cc in range(merged.min_col,merged.max_col+1):values[rr,cc]=value
            for ri in range(3,sheet.max_row+1):
                batch,req,major,count,maximum,score,rank,average=[values.get((ri,j)) for j in range(1,9)]
                if not major or not req or '艺术' in str(batch):continue
                c.add(src,'南京邮电大学',sheet.title,2026,track(str(req)),str(major),str(req),score,batch=str(batch)+'（具体批次未标注）',source_row=ri,count=str(count) if count is not None else None,rank=str(rank) if rank is not None else None,maximum=maximum,average=average,note='来源工作表：'+sheet.title)
    print('NJUPT',len(c.records),flush=True)
    # Official year/province/subject/requirement/major/score are present in the same PDF table.
    url='https://zsb.ecust.edu.cn/2026/0929/c2308a193875/page.htm';raw,_=get(c,url,'ecust-index.html')
    if raw:
        for a in soup(raw).select('.wp_articlecontent a[href]'):
            province=a.get_text('',strip=True)
            if province not in PROVINCES or not a['href'].endswith('.pdf'):continue
            pdf,src=get(c,urllib.parse.urljoin(url,a['href']),'ecust-'+str(list(PROVINCES).index(province))+'.pdf',400000)
            if not pdf:continue
            doc=pymupdf.open(stream=pdf,filetype='pdf')
            for pn,page in enumerate(doc,1):
                for t in page.find_tables().tables:
                    values=t.extract();header=None
                    for ri,row in enumerate(values,1):
                        row=[re.sub(r'\s+','',str(v or '')) for v in row]
                        if '年份' in row and '专业' in row and '最低分' in row:header=row;continue
                        if not header or len(row)!=len(header):continue
                        r=dict(zip(header,row))
                        if r.get('年份')!='2026' or r.get('省市')!=province:continue
                        category=r.get('科类','')
                        if category not in ['物理类','历史类']:continue
                        code=re.search(r'[（(](\d{3})[）)]$',r['选考科目要求'])
                        c.add(src,'华东理工大学',province,2026,track(category),r['专业'],r['选考科目要求'],r['最低分'],batch=r.get('批次') or '普通本科（批次未标注）',group=code[1] if code else '',source_row=pn*10000+ri,maximum=r.get('最高分'),average=r.get('平均分'))
    print('ECUST cumulative',len(c.records),flush=True)
    # XJTLU publishes genuine admission categories, not each child major's invented score.
    url='https://www.xjtlu.edu.cn/zh/admissions/domestic/ug/2023luqushuju';raw,src=get(c,url,'xjtlu-2026.html')
    if raw and '2026年分省录取数据' in soup(raw).get_text():
        for table in soup(raw).select('table'):
            heading=table.find_previous('h2');name=heading.get_text('',strip=True) if heading else ''
            province=next((p for p in PROVINCES if name.startswith(p)),None)
            if not province:continue
            values=rows(table);header=values[0]
            if '科类' not in header:continue
            for ri,row in enumerate(values[1:],2):
                if len(row)!=len(header):continue
                r=dict(zip(header,row));req=r.get('选考科目要求',r.get('招生专业组',''));major=r.get('招生专业类',r.get('大类',''))
                c.add(src,'西交利物浦大学',province,2026,track(r.get('科类','')),major,req,r.get('最低分'),source_row=list(PROVINCES).index(province)*100+ri,count=r.get('录取数'),maximum=r.get('最高分'),note='按大类实际招生，未拆分组内子专业。')
    # UJS: discover actual 2026 article links from each selected province list.
    root='https://zb.ujs.edu.cn/lnfs.htm';raw,_=get(c,root,'ujs-index.html')
    if raw:
        links={a.get_text('',strip=True):urllib.parse.urljoin(root,a['href']) for a in soup(raw).select('a[href]') if a.get_text('',strip=True) in PRIORITY}
        for province,url in links.items():
            listing,_=get(c,url,'ujs-list-'+str(PRIORITY.index(province))+'.html')
            if not listing:continue
            article=next((urllib.parse.urljoin(url,a['href']) for a in soup(listing).select('a[href]') if '2026年在'+province+'录取情况' in a.get_text()),None)
            if not article:continue
            page,src=get(c,article,'ujs-'+str(PRIORITY.index(province))+'.html')
            if not page:continue
            for table in soup(page).select('table'):
                values=rows(table)
                for hi,header in enumerate(values):
                    if '选考科目' not in header or '最低分' not in header or not ('专业' in header or '录取专业' in header):continue
                    for ri,row in enumerate(values[hi+1:],hi+2):
                        if len(row)!=len(header):continue
                        r=dict(zip(header,row));req=r.get('选考科目','');typ=r.get('录取类型','')
                        if '艺术' in typ:continue
                        c.add(src,'江苏大学',province,2026,track(req),r.get('专业',r.get('录取专业','')),req,r.get('最低分'),batch=(typ or '普通类')+'（具体批次未标注）',source_row=ri,count=r.get('录取人数'),maximum=r.get('最高分'),average=r.get('平均分'))
                    break
    print('UJS cumulative',len(c.records),flush=True)
    # BSU ordinary academic majors only; athletic/artistic scores explicitly excluded.
    codes={'吉林':22,'江西':36,'重庆':50,'贵州':52,'四川':51,'广东':44,'河南':41,'河北':13,'山西':14,'青海':63}
    for province,code in codes.items():
        url=f'https://bm.bsu.edu.cn/lscj/index.aspx?pprov={code}&type=1&year=2026'
        raw,src=get(c,url,'bsu-'+str(code)+'.html')
        if not raw:continue
        for table in soup(raw).select('table'):
            values=rows(table)
            for hi,h in enumerate(values):
                if not all(x in h for x in ['科类','招生专业名称','选考科目要求','最低分','最高分']):continue
                for ri,row in enumerate(values[hi+1:],hi+2):
                    if len(row)!=len(h):continue
                    r=dict(zip(h,row));cat=r.get('科类','')
                    if cat not in ['物理类','历史类']:continue
                    c.add(src,'北京体育大学',province,2026,track(cat),r.get('招生专业名称'),r.get('选考科目要求'),r.get('最低分'),source_row=ri,maximum=r.get('最高分'),average=r.get('平均分'))
                break
    # FDZC dynamic public query renders record-level requirements and final admitted scores.
    for province,code in codes.items():
        url=f'https://zsb.fdzcxy.edu.cn/main/query/lnlqfs/nf/2026/kslx/1/kldm/5/sf/{code}.html';raw,src=get(c,url,'fdzc-'+str(code)+'.html')
        if not raw:continue
        for table in soup(raw).select('table'):
            values=rows(table)
            if not values or not all(x in values[0] for x in ['专业','科类','选考要求','最低分']):continue
            header=values[0]
            for ri,row in enumerate(values[1:],2):
                if len(row)!=len(header):continue
                r=dict(zip(header,row));cat=r.get('科类','')
                if cat not in ['物理类','历史类']:continue
                c.add(src,'福州大学至诚学院',province,2026,track(cat),r['专业'],r['选考要求'],r['最低分'],source_row=ri,count=r.get('录取人数'),maximum=r.get('最高分'),average=r.get('平均分'))
    # CUIT source explicitly excludes collection rounds, preserving that fact in notes.
    url='https://zs.cuit.edu.cn/info/1096/1742.htm';raw,src=get(c,url,'cuit-sichuan.html')
    if raw:
        for table in soup(raw).select('table'):
            values=rows(table)
            for hi,h in enumerate(values):
                h=[re.sub(r'\s+','',x) for x in h]
                if not all(x in h for x in ['科类','选科','专业名称','最低分']):continue
                for ri,row in enumerate(values[hi+1:],hi+2):
                    if len(row)!=len(h):continue
                    r=dict(zip(h,row));cat=re.sub(r'\s+','',r.get('科类',''))
                    if cat not in ['物理类','历史类']:continue
                    c.add(src,'成都信息工程大学','四川',2026,track(cat),r['专业名称'],r['选科'],r['最低分'],batch='本科批B段',group=r.get('院校专业组',''),source_row=ri,rank=r.get('最低位次'),maximum=r.get('最高分'),average=r.get('平均分'),note='官方统计：不含征集；中外合作等专业名称按原文保留。')
                break
    # GUAT same-table requirements; summary/group minimum rows are not admissions.
    for province,article in [('贵州',2049),('河北',2048),('陕西',2037)]:
        url=f'https://zsw.guat.edu.cn/info/1022/{article}.htm';raw,src=get(c,url,'guat-'+str(article)+'.html')
        if not raw:continue
        for table in soup(raw).select('table'):
            values=rows(table)
            for hi,h in enumerate(values):
                h=[re.sub(r'\s+','',x) for x in h]
                if not all(x in h for x in ['选考科目','录取专业','最低分']):continue
                for ri,row in enumerate(values[hi+1:],hi+2):
                    if len(row)!=len(h):continue
                    r=dict(zip(h,row));req=r.get('选考科目','')
                    c.add(src,'桂林航天工业学院',province,2026,track(req),r.get('录取专业'),req,r.get('最低分'),source_row=ri,maximum=r.get('最高分'),average=r.get('平均分'))
                break
    # HHSTU mixed art/sport/ordinary table; only explicitly ordinary tracks.
    url='https://zs.hhstu.edu.cn/info/1010/6849.htm';raw,src=get(c,url,'hhstu-henan.html')
    if raw:
        for table in soup(raw).select('table'):
            values=rows(table)
            for ri,row in enumerate(values,1):
                if not row or '普通' not in row[0] or any(x in row[0] for x in ['艺术','体育']):continue
                if len(row)!=8:continue
                cat,group,req,major,plan,score,line,note=row
                c.add(src,'黄河科技学院','河南',2026,track(cat),major,req,score,batch=('普通专科' if '专科' in cat else '普通本科')+'（具体批次未标注）',group=group,source_row=ri,note=cat+'；'+note)
    c.save('gaokao-2026-supplement-20261210-v1')

if __name__=='__main__':main()
