"""2025 Shanxi/Qinghai only, official actual major admissions; sequential <=30 MiB."""
import io,re,urllib.parse
import openpyxl

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from supplement_common import Collector,rows,soup
from acquire_official_2026 import get,track

def main():
    c=Collector('2025-sx-qh',30*1024**2)
    root='https://zs.njupt.edu.cn/'
    raw,_=get(c,root,'njupt-index.html')
    url=next(urllib.parse.urljoin(root,a['href']) for a in soup(raw).select('a[href]') if '2025年录取情况统计表' in a.get_text())
    raw,src=get(c,url,'njupt-2025.xlsx')
    if raw:
        book=openpyxl.load_workbook(io.BytesIO(raw),data_only=True)
        for name in ['山西','青海']:
            s=book[name];assert '2025年各专业录取' in s.cell(1,1).value
            values={(cell.row,cell.column):cell.value for line in s for cell in line}
            for merged in s.merged_cells.ranges:
                for rr in range(merged.min_row,merged.max_row+1):
                    for cc in range(merged.min_col,merged.max_col+1):values[rr,cc]=s.cell(merged.min_row,merged.min_col).value
            for ri in range(3,s.max_row+1):
                batch,req,major,count,maximum,score,rank,average=[values.get((ri,j)) for j in range(1,9)]
                if not major or not req or '艺术' in str(batch):continue
                c.add(src,'南京邮电大学',name,2025,track(req),major,req,score,batch=str(batch)+'（具体批次未标注）',count=str(count),rank=str(rank),maximum=maximum,average=average,source_row=ri,note='来源工作表：'+name)
    root='https://zb.ujs.edu.cn/lnfs.htm';raw,_=get(c,root,'ujs-index.html')
    if raw:
        links={a.get_text('',strip=True):urllib.parse.urljoin(root,a['href']) for a in soup(raw).select('a[href]') if a.get_text('',strip=True) in ['山西','青海']}
        for province,url in links.items():
            listing,_=get(c,url,'ujs-list-'+province+'.html')
            if not listing:continue
            article=next((urllib.parse.urljoin(url,a['href']) for a in soup(listing).select('a[href]') if '2025年在'+province+'录取情况' in a.get_text()),None)
            if not article:
                c.issues.append({'province':province,'source':url,'reason':'2025 article absent in public list'});continue
            raw,src=get(c,article,'ujs-'+province+'.html')
            if not raw:continue
            for table in soup(raw).select('table'):
                values=rows(table)
                for hi,h in enumerate(values):
                    if '选考科目' not in h or '最低分' not in h or not ('专业' in h or '录取专业' in h):continue
                    for ri,row in enumerate(values[hi+1:],hi+2):
                        if len(row)!=len(h):continue
                        r=dict(zip(h,row));typ=r.get('录取类型','');req=r.get('选考科目','')
                        if '艺术' in typ:continue
                        c.add(src,'江苏大学',province,2025,track(req),r.get('专业',r.get('录取专业','')),req,r['最低分'],batch=(typ or '普通类')+'（具体批次未标注）',count=r.get('录取人数'),maximum=r.get('最高分'),average=r.get('平均分'),source_row=ri)
                    break
    for province,code in [('山西',14),('青海',63)]:
        url=f'https://bm.bsu.edu.cn/lscj/index.aspx?pprov={code}&type=1&year=2025';raw,src=get(c,url,'bsu-'+str(code)+'.html')
        if raw:
            for table in soup(raw).select('table'):
                values=rows(table)
                for hi,h in enumerate(values):
                    if not all(x in h for x in ['科类','招生专业名称','选考科目要求','最低分']):continue
                    for ri,row in enumerate(values[hi+1:],hi+2):
                        if len(row)!=len(h):continue
                        r=dict(zip(h,row));cat=r.get('科类','')
                        if cat not in ['物理类','历史类']:continue
                        c.add(src,'北京体育大学',province,2025,track(cat),r['招生专业名称'],r['选考科目要求'],r['最低分'],source_row=ri,maximum=r.get('最高分'),average=r.get('平均分'))
                    break
        url=f'https://zsb.fdzcxy.edu.cn/main/query/lnlqfs/nf/2025/kslx/1/kldm/5/sf/{code}.html';raw,src=get(c,url,'fdzc-'+str(code)+'.html')
        if raw:
            for table in soup(raw).select('table'):
                values=rows(table)
                if not values or not all(x in values[0] for x in ['专业','科类','选考要求','最低分']):continue
                h=values[0]
                for ri,row in enumerate(values[1:],2):
                    if len(row)!=len(h):continue
                    r=dict(zip(h,row));cat=r.get('科类','')
                    if cat not in ['物理类','历史类']:continue
                    c.add(src,'福州大学至诚学院',province,2025,track(cat),r['专业'],r['选考要求'],r['最低分'],count=r.get('录取人数'),maximum=r.get('最高分'),average=r.get('平均分'),source_row=ri)
    for province,url in [('山西','https://zsb.xujc.com/2025/1127/c2719a163160/pagem.htm'),('青海','https://zsb.xujc.com/2025/0728/c2719a161246/page.htm')]:
        raw,src=get(c,url,'xujc-'+province+'.html')
        if not raw:continue
        text=soup(raw).get_text('',strip=True)
        if '2025年'+province+'省普通类录取情况统计表' not in text:raise ValueError('Unexpected source title')
        for table in soup(raw).select('.wp_articlecontent table'):
            values=rows(table)
            if not values or '最低分' not in values[0] or '专业' not in values[0]:continue
            h=values[0]
            for ri,row in enumerate(values[1:],2):
                if len(row)!=len(h):continue
                r=dict(zip(h,row));req=r.get('选考科目','')
                c.add(src,'厦门大学嘉庚学院',province,2025,track(r.get('投档单位','')) or track(req),r['专业'],req,r['最低分'],group=r.get('投档单位',''),count=r.get('录取人数'),maximum=r.get('最高分'),average=r.get('平均分'),source_row=ri)
    c.save('gaokao-2025-sx-qh-20261210-v1')

if __name__=='__main__':main()
