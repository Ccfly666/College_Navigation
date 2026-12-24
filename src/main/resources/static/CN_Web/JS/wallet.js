(function(){
'use strict';
new Vue({el:'#wallet',data:{balance:'0.00',records:[],requests:[],pageNum:1,pages:0,total:0,amount:'100.00',channel:'WECHAT',busy:false,error:'',notice:'',username:''},
 created(){axios.post('/getusername').then(r=>{this.username=r.data.username;this.load(1)}).catch(this.fail)},
 methods:{
 fail(e){this.error=e.response&&e.response.status===401?'请先登录后使用自己的钱包':e.response&&e.response.data&&e.response.data.msg||e.message||'请求失败，请重试'},
 apply(d){this.balance=d.balance;this.records=d.records;this.pageNum=d.pageNum;this.pages=d.pages;this.total=d.total},
 load(page){return Promise.all([axios.get('/api/wallet',{params:{pageNum:page}}).then(r=>this.apply(r.data.data)),axios.get('/api/wallet/requests').then(r=>this.requests=r.data.data)]).catch(this.fail)},
 recharge(){
  if(this.busy)return;this.error='';this.notice='';
  const value=String(this.amount).trim();
  if(!/^(?:0|[1-9]\d{0,4})(?:\.\d{1,2})?$/.test(value)||Number(value)<=0||Number(value)>10000){this.error='请输入大于0且不超过10000元的金额，最多两位小数';return}
  const storage='college-wallet-recharge:'+this.username;let pending;
  try{pending=JSON.parse(localStorage.getItem(storage)||'null')}catch(e){}
  if(!pending||pending.amount!==value||pending.channel!==this.channel)pending={amount:value,channel:this.channel,requestKey:'request_'+Date.now()+'_'+Math.random().toString(36).slice(2)};
  localStorage.setItem(storage,JSON.stringify(pending));this.busy=true;
  return axios.post('/api/wallet/recharge',pending).then(()=>{localStorage.removeItem(storage);this.notice='充值申请已提交，等待管理员确认；当前余额未增加';return this.load(1)}).catch(this.fail).finally(()=>this.busy=false)
 },
 type(t){return t==='RECHARGE'?'充值':'订单余额支付'},
 status(t){return {PENDING:'待确认',APPROVED:'已入账',REJECTED:'已驳回'}[t]||t},
 note(row){return row.business_id||(row.transaction_type==='RECHARGE'?'充值入账':'订单余额支付')}
}});
})();
