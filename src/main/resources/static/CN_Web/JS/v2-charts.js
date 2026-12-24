const colors=['#3266ed','#17b5a0','#ff9e45','#8762e7','#f27583','#319bd2']
const fmt=n=>Number(n).toLocaleString('zh-CN')
Vue.component('plot',{
 props:['opt','h'],render(h){return h('div',{style:{height:this.h+'px',width:'100%',minWidth:0}})},
 mounted(){this.chart=echarts.init(this.$el);this.draw();this.obs=new ResizeObserver(()=>this.chart.resize());this.obs.observe(this.$el);this.chart.on('click',p=>this.$emit('choose',p.name))},
 watch:{opt(){this.draw()}},
 methods:{draw(){this.chart.setOption({color:colors,animationDuration:430,textStyle:{fontFamily:'Microsoft YaHei, sans-serif',color:'#51617d'},tooltip:{trigger:'item',confine:true},...this.opt},true)}},
 beforeDestroy(){this.obs.disconnect();this.chart.dispose()}
})
const grid={top:34,right:22,bottom:15,left:10,containLabel:true}
const numAxis={type:'value',splitLine:{lineStyle:{color:'#e9edf4',type:'dashed'}},axisLabel:{fontSize:11}}
const cats=a=>({type:'category',data:a,axisTick:{show:false},axisLine:{lineStyle:{color:'#d8e3f0'}},axisLabel:{color:'#667895',margin:13}})
function graph(axis,series,unit='',compact=false){
 return {grid:{...grid,top:compact?35:43,right:compact?6:25,left:compact?6:12},tooltip:{trigger:'axis',confine:true,formatter:rows=>rows[0].axisValue+'<br>'+rows.map(r=>r.marker+r.seriesName+'　'+fmt(r.value)+unit).join('<br>')},
 legend:{show:series.length>1,top:0,itemWidth:12,itemHeight:8},xAxis:{...cats(axis),axisLabel:{color:'#697b95',fontSize:11,hideOverlap:true}},yAxis:{...numAxis,show:!compact,scale:true},
 series:series.map(([name,data,type],i)=>({name,data,type:type||'line',smooth:.28,symbol:'circle',symbolSize:8,barMaxWidth:32,
 itemStyle:{borderRadius:[6,6,0,0],color:compact?new echarts.graphic.LinearGradient(0,0,0,1,[{offset:0,color:'#4076ee'},{offset:1,color:'#a2cdff'}]):colors[i]},
 lineStyle:{width:3},label:{show:compact||series.length==1||axis.length<2,position:'top',fontSize:11,color:'#3d506f'},areaStyle:!type&&series.length==1?{color:new echarts.graphic.LinearGradient(0,0,0,1,[{offset:0,color:'#4780ff65'},{offset:1,color:'#4780ff03'}])}:undefined}))}
}
function donut(array){
 return {tooltip:{formatter:'{b} · {c}（{d}%）',confine:true},legend:{orient:'vertical',right:'4%',top:'middle',itemHeight:10,itemWidth:10,icon:'circle',formatter:n=>n+'    '+array.find(a=>a.name==n).value},series:[{type:'pie',radius:['47%','74%'],center:['31%','51%'],label:{show:false},itemStyle:{borderWidth:3,borderColor:'#fff',borderRadius:6},data:array}]}
}
const charts={
 methods:{
 trend(small){let v=D.years.slice(small?-6:-this.span);return graph(v.map(d=>d.year),[['报名人数',v.map(d=>d.numb),small?'bar':null]],' 万人',small)},
 bars(arr,unit,alt){
 let a=arr.slice().sort((a,b)=>b.value-a.value)
 return {grid:{...grid,top:20,right:61},tooltip:{trigger:'axis',confine:true,formatter:s=>s[0].name+' · '+s[0].value+unit},yAxis:{...cats(a.map(o=>o.name)),inverse:true,axisLabel:{color:'#41506a',interval:0,fontSize:12,width:117,overflow:'break'}},xAxis:{...numAxis,show:false,max:unit?alt?100:'dataMax':'dataMax'},series:[{type:'bar',barMaxWidth:15,showBackground:true,backgroundStyle:{color:'#f2f5fb',borderRadius:5},itemStyle:{borderRadius:5,color:i=>alt?['#14af99','#4bcab8'][i.dataIndex%2]:['#4374ea','#7399fa'][i.dataIndex%2]},label:{show:true,position:'right',formatter:'{c}'+unit},data:a.map(o=>o.value)}]}
 },
 comboBars(rows,unit){
  const option=this.bars(rows,unit,false);
  const values=rows.map(row=>Number(row.value));
  const low=Math.min(...values),high=Math.max(...values);
  const shades=[220,190,157,272,329,30];
  option.series[0].itemStyle.color=params=>{
   const value=Number(params.value);
   const strength=high===low?1:(value-low)/(high-low);
   const hue=shades[params.dataIndex%shades.length];
   const saturation=Math.round(30+strength*60);
   const lightness=Math.round(80-strength*32);
   return new echarts.graphic.LinearGradient(0,0,1,0,[
    {offset:0,color:'hsl('+hue+','+Math.max(25,saturation-8)+'%,'+Math.min(88,lightness+10)+'%)'},
    {offset:1,color:'hsl('+hue+','+saturation+'%,'+lightness+'%)'}
   ]);
  };
  return option;
 },
 radar(arr,max){return {radar:{indicator:arr.map(d=>({name:d.name,max})),radius:'66%',axisName:{color:'#344567'},splitArea:{areaStyle:{color:['#edf3ff','#f8faff']}},splitLine:{lineStyle:{color:'#d3def5'}}},series:[{type:'radar',lineStyle:{width:2.5},symbolSize:7,data:[{value:arr.map(d=>d.value),name:'得分',areaStyle:{color:'#5583f980'}}]}]}}
 },
 computed:{
 metrics(){return [['2025 全国报名',fmt(D.years.at(-1).numb),'万人','Users'],['2025 录取院校',fmt(D.enrollmentSchools),'所','University'],['2025 录取记录',fmt(D.current),'条','Files'],['选科组合',12,'种','Layers']]},
 ranking(){return (this.dt?D.geo25:D.people).slice().sort((a,b)=>b.value-a.value)},
 selectedValue(){let p=this.ranking.find(o=>o.name==this.region);return p?p.value+(this.dt?' 所':' 万人 · '+p.scope):''},
 mapOpt(){
 let unit=this.dt?' 所':' 万人'
 return {tooltip:{confine:true,formatter:d=>d.name+'　'+(isFinite(d.value)?d.value+unit+((d.data&&d.data.scope)?' · '+d.data.scope:''):'未收录')},visualMap:{min:0,max:Math.ceil(this.ranking[0].value),inRange:{color:['#e5f3ff','#9ad5fa','#4899ec','#254bcc']},itemHeight:86,itemWidth:11,calculable:true,left:3,bottom:4,text:['高','低']},series:[{type:'map',map:'china',layoutCenter:['51%','51%'],layoutSize:'97%',itemStyle:{borderColor:'#fff',borderWidth:1,areaColor:'#eff3fb'},emphasis:{itemStyle:{areaColor:'#ffc15f'}},label:{show:false},data:this.ranking.map(r=>r.name===this.region?{...r,itemStyle:{areaColor:'#ffaf4b'},label:{show:true,color:'#172956'}}:r)}]}
 },
 lineProvs(){return D.people.map(r=>r.name)},
 provinceRows(){return this.lineProv=='山东'?[]:[...D.new,...D.old,...D.other].filter(r=>r.province==this.lineProv).sort((a,b)=>a.year-b.year)},
 lineYears(){return this.provinceRows.map(r=>r.year)},
 lines(){return this.provinceRows.filter(r=>!this.lineYear||this.lineYear==r.year)},
 lineOpt(){const row=this.lines[0],names='physicalscore'in row?{physicalscore:'物理类',historyscore:'历史类'}:'science1'in row?{science1:'理科一本',science2:'理科二本',liberal1:'文科一本',liberal2:'文科二本'}:{score:'原表记录（批次未标）'};return graph(this.lines.map(r=>r.year),Object.keys(names).map(k=>[names[k],this.lines.map(r=>r[k]||'-'),this.lines.length===1?'bar':null]),' 分')},
 ops(){let pairs=(names,a)=>names.split(' ').map((name,i)=>({name,value:a[i]}));return [{name:'月度访问量 · 次',opt:graph('1月 2月 3月 4月 5月 6月'.split(' '),[['访问量',[50,22,17,43,30,56],'bar']],' 次')},{name:'商品类别分布',opt:donut(pairs('文学 法学 哲学 理学 艺术类 工学',[56,45,38,42,28,42]))},{name:'本周用户活跃趋势 · 样例值',opt:graph('周一 周二 周三 周四 周五 周六 周日'.split(' '),[['活跃值',[65,78,86,72,80,92,85]]])},{name:'用户测评类型分布',opt:donut(pairs('实践型 研究型 社会型 艺术型 常规型',[27,29,23,21,21]))}]}
 }
}
