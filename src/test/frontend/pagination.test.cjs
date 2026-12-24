const fs = require('fs');
const vm = require('vm');
const assert = require('assert/strict');
const path = require('path');
const root = path.resolve(__dirname, '../../..');
const warnings = [];
function view(name, responder) {
    const html = fs.readFileSync(path.join(root, 'src/main/resources/static/CN_Web/HTML', name + '.html'), 'utf8');
    const scripts = [...html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi)].map(m => m[1]);
    scripts.forEach(script => new vm.Script(script));
    const script = scripts.find(s => s.includes('new Vue'));
    let config;
    const stop = {};
    const elements = new Map();
    const context = vm.createContext({
        Vue: function(value) { config = value; throw stop; },
        axios: {post: (url, body) => responder(url, body)},
        cocoMessage: {error: message => warnings.push(message), info() {}, success() {}},
        console: {log() {}, error() {}},
        document: {getElementById(id) { if (!elements.has(id)) elements.set(id, {checked:false}); return elements.get(id); }, querySelectorAll() { return []; }},
        window: {}, setTimeout() {}
    });
    try { vm.runInContext(script, context); } catch (error) { if (error !== stop) throw error; }
    assert.ok(config);
    const data = config.data;
    data.$nextTick = fn => fn(); data.$set = (object, key, value) => object[key] = value;
    for (const [name, fn] of Object.entries(config.methods)) data[name] = fn.bind(data);
    return data;
}
function page(body, records) {
    const pageNum = Math.max(1, Math.min(3, body.pageNum || 1));
    return {records: records || [{id: pageNum, name:'row'+pageNum, money:10, good:0, bad:0}], total:25, pageNum, pageSize:10, pages:3};
}
async function run() {
    const calls=[];
    const respond=(url, body) => {
        calls.push({url,body});
        if (['/get_goodcomment','/get_badcomment','/get_naturecomment'].includes(url)) return Promise.resolve({data:{data:8}});
        const data=page(body);
        return Promise.resolve({data: url.startsWith('/admin_') ? data : {code:1,data}});
    };
    const index=view('index',respond);
    assert.equal(index.majorlist.length,0);
    index.volunteerPolicy=JSON.parse(fs.readFileSync(path.join(root,'src/main/resources/static/data/volunteer-312-policy.json'),'utf8'));index.volunteerPolicyLoaded=true;index.select_score=600;
    index.main_subject='历史';index.second_subject=['政治','地理'];
    index.start_select(); await new Promise(setImmediate);
    assert.equal(index.majorPage,1);assert.equal(index.majorTotal,25);assert.equal(index.major_load,0);
    await index.loadMajorPage(2);assert.equal(index.majorPage,2);assert.equal(index.majorlist[0].id,2);
    index.sortByScoreDescending();await new Promise(setImmediate);
    assert.equal(calls.at(-1).body.sort,'scoreDesc');assert.equal(index.majorPage,1);
    await index.loadResourcePage(2);assert.equal(index.resourcePage,2);assert.equal(index.book_id[0],2);
    index.get_classdata();await new Promise(setImmediate);
    assert.equal(calls.at(-1).url,'/get_classdata');assert.equal(index.resourcePage,1);
    index.get_comment('计算机类',0,2);await new Promise(setImmediate);assert.equal(index.commentPage,2);assert.equal(index.commentTotal,25);
    const admin=view('admin',respond);
    await admin.getuserdata(2);await admin.getcommentdata(3);await admin.getgoodsdata(1);
    assert.equal(admin.user_page,2);assert.equal(admin.comment_page,3);assert.equal(admin.goods_page,1);
    assert.equal(admin.userPages,3);assert.equal(admin.commentPages,3);assert.equal(admin.goodsPages,3);
    admin.user_nextpage();await new Promise(setImmediate);assert.equal(admin.user_page,3);assert.equal(admin.comment_page,3);
    await admin.getuserdata({type:'click'});assert.equal(admin.user_page,1);
    const failed=view('index',()=>Promise.reject(new Error('network')));
    failed.majorQuery={};await failed.loadMajorPage(1);assert.equal(failed.major_load,0);assert.equal(failed.major_flag,0);
    const pending=[];const racing=view('index',(url,body)=>new Promise(resolve=>pending.push({resolve,body})));
    racing.majorQuery={};const first=racing.loadMajorPage(1);const second=racing.loadMajorPage(2);
    pending[1].resolve({data:{data:page(pending[1].body)}});await second;
    pending[0].resolve({data:{data:page(pending[0].body)}});await first;assert.equal(racing.majorPage,2);
    console.log('PASS: view syntax, volunteer paging/sort, resource switching, comment paging, independent admin pages, failure recovery, stale response handling');
}
run().catch(error=>{console.error(error);process.exitCode=1;});
