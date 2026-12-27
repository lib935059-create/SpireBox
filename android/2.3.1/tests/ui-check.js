const fs=require('fs'),assert=require('assert'),vm=require('vm');
const html=fs.readFileSync('../assets/app.html','utf8');
function dashboard(extra={}) {
 const nodes={},buttons=[],calls=[];
 function add(id){return nodes[id]={
   style:{},classList:{toggle(k,v){this[k]=v}},setAttribute(k,v){this[k]=v},
   appendChild(){},append(){},open:false,showModal(){assert(!this.open);this.open=true},close(){this.open=false}
 }}
 for(const match of html.matchAll(/id="([a-zA-Z0-9]+)"/g))add(match[1]);
 for(let i=0;i<6;i++){add('role'+i);add('btn'+i)}
 for(let i=0;i<3;i++)buttons.push(add('_'+i));
 const data={tower:1,installed:[],phase:"off",paired:true,guideSeen:false,deviceFamily:'vivo',guideChoice:0,dozeExemption:0,...extra};
 const env={
   Box:{get:()=>JSON.stringify(data),act:(...x)=>calls.push(x)},
   document:{getElementById:i=>nodes[i],querySelectorAll:s=>s=='#pilot button'?buttons:[],
             createElement:()=>add('tmp'),createTextNode:x=>x},
   setTimeout(){},setInterval(){},window:{}};
 vm.createContext(env);
 vm.runInContext(html.split('<script>')[1].split('</script>')[0],env);
 const click=id=>{
   const tag=html.match(new RegExp('<button[^>]*id="'+id+'"[^>]*>'))[0];
   vm.runInContext(tag.match(/onclick="([^"]+)"/)[1],env);
 };
 return {nodes,buttons,calls,data,env,click};
}
const {nodes,buttons,calls,data,env,click}=dashboard();
assert(!nodes.asc&&!nodes.heart&&buttons.every(x=>x.disabled));
assert(nodes.bgGuide.open&&nodes.bgSteps.textContent.includes('允许后台高耗电'));
click('dismissGuide');
assert.deepStrictEqual(calls.pop(),['guideSeen',0]);
env.refresh();
assert(!nodes.bgGuide.open&&!dashboard({guideSeen:true}).nodes.bgGuide.open);
const generic=dashboard({tower:2,deviceFamily:'android',target:'1.9.0'});
assert(generic.nodes.bgGuide.open&&generic.nodes.bgSteps.textContent.includes('不限制'));
assert(generic.env.homePage()&&!generic.nodes.bgGuide.open);
for(const tower of [1,2]){
 const active=dashboard({tower,running:true,live:tower===1,phase:'playing'});
 assert(!active.nodes.bgGuide.open);
 active.click('backgroundHelp');
 assert(active.nodes.bgGuide.open);
 active.click('openSettings');
 assert.deepStrictEqual(active.calls,[['battery',0]]);
 assert(active.nodes.bgGuide.open);
 active.data.dozeExemption=1;active.env.refresh();
 assert(active.nodes.bgStatus.textContent.includes('已豁免'));
 assert(active.env.homePage()&&!active.nodes.bgGuide.open);
}
assert(!dashboard({phase:'error',msg:'游戏已断开，AI 已停止。'}).nodes.bgWarning.hidden);
assert(!dashboard({tower:2,interrupted:true}).nodes.bgWarning.hidden);
assert(dashboard({phase:'error',guideSeen:true,msg:'divergence'}).nodes.bgWarning.hidden);
console.log("Dashboard: first visit, skip, return, settings during service, disconnect help PASS");
const modes=html.match(/id="pilot">(.+?)<\/div>/)[1].split('onclick="');
for(let mode=0;mode<3;mode++){
 Object.assign(data,{tower:1,phase:'playing',floor:17,ascension:20,online:1,synced:true,mode,live:true,running:true,hint:'防御'});
 env.refresh();
 assert(nodes.version.textContent.includes('A20')&&buttons[mode].classList.on&&!buttons[mode].disabled);
 vm.runInContext(modes[mode+1].split('"')[0],env);
 assert.deepStrictEqual(calls.pop(),['mode',mode]);
}
data.synced=false;env.refresh();
assert(!buttons[0].disabled&&buttons[1].disabled&&buttons[2].disabled);
assert(nodes.mini.style.display==='block');
click('mini');assert.deepStrictEqual(calls.pop(),['mini',0]);
Object.assign(data,{tower:2,phase:'ready',live:false,target:'1.9.0'});
env.refresh();
assert(nodes.badge.textContent.includes('0.115.0'));
assert(nodes.mini.style.display==='block');
assert(!calls.length);
console.log("Dashboard: offline, mode commands, unsynced, manual PiP, tower switch PASS");
const one=dashboard({guideSeen:true,modelReady:false,oneMask:0});
one.env.scrollTo=()=>{};
one.click('start');
assert(vm.runInContext("cur",one.env)===1&&one.calls.length===0);
assert(one.nodes.oneCount.textContent.includes('0 / 3'));
for(const [name,mask] of [['onePolicy',1],['oneForecast',6],['oneAll',7]]){
 one.click(name);assert.deepStrictEqual(one.calls.pop(),['oneDownload',mask]);
}
one.click('oneImport');assert.deepStrictEqual(one.calls.pop(),['oneImport',0]);
Object.assign(one.data,{oneJob:true,progress:'出牌模型 · 5%'});one.env.refresh();
assert(one.nodes.oneAll.disabled&&one.nodes.start.disabled&&!one.nodes.onePause.hidden);
one.click('onePause');assert.deepStrictEqual(one.calls.pop(),['onePause',0]);
Object.assign(one.data,{oneJob:false,progress:'',modelReady:true,oneMask:1});one.env.refresh();
assert(one.nodes.onePause.hidden&&one.nodes.oneForecast.textContent.includes('97.5'));
one.click('start');assert.deepStrictEqual(one.calls.pop(),['start',0]);
Object.assign(one.data,{oneMask:7});one.env.refresh();
assert(one.nodes.oneCount.textContent.includes('3 / 3')&&one.nodes.oneAll.textContent.includes('校验'));
console.log("PASS initial route, optional models, pause, import, play and upgrade state");

const keywords={vivo:'后台高耗电',xiaomi:'无限制',oppo:'应用耗电管理',oneplus:'更多设置',
 realme:'允许后台活动',huawei:'允许后台活动',honor:'自动管理',samsung:'休眠',meizu:'后台管理',android:'不限制'};
const opts=Array.from(html.matchAll(/<option value="([a-z]+)"/g),m=>m[1]);
assert.deepStrictEqual(opts,Array.from(vm.runInContext('guideFamilies',env)));
assert.deepStrictEqual(opts.slice(1),Object.keys(keywords));
for(const tower of [1,2]){
 for(const [family,word] of Object.entries(keywords)){
  const d=dashboard({tower,deviceFamily:family});
  assert(d.nodes.bgSteps.textContent.includes(word),family);
  assert(d.nodes.bgLock.textContent&&d.nodes.bgStart.textContent);
  assert(d.nodes.bgStatus.textContent.includes('未豁免'));
  d.click('openOptimization');assert.deepStrictEqual(d.calls.pop(),['optimization',0]);
  const extra=d.nodes.openStartup.hidden?'openInfo':'openStartup';
  d.click(extra);assert.deepStrictEqual(d.calls.pop(),[extra==='openInfo'?'appInfo':'startup',0]);
  d.env.chooseProfile(9);assert.deepStrictEqual(d.calls.pop(),['guideChoice',9]);
  d.env.refresh();assert(d.nodes.bgSteps.textContent.includes('后台管理'));
  d.env.chooseProfile(0);assert(d.nodes.bgSteps.textContent.includes(word));
  d.data.dozeExemption=-1;d.env.refresh();assert(d.nodes.bgStatus.textContent.includes('未知'));
  assert(!d.calls.some(c=>c[0]==='start'||c[0]==='stop'));
 }
}
assert(dashboard({deviceFamily:'mystery',guideChoice:192}).nodes.bgSteps.textContent.includes('不限制'));
assert(dashboard({deviceFamily:'android',guideChoice:2}).nodes.bgSteps.textContent.includes('无限制'));
for(const state of [{probeActive:true},{progress:'导入中'},{interrupted:true},{running:true}])
 assert(!dashboard(state).nodes.bgGuide.open);
console.log('PASS 10 profiles on both towers, override, battery state, buttons, no interference');
for(const tower of [1,2]){
  const resumed=dashboard({tower,running:true,guideSeen:true,deviceFamily:'xiaomi',
     guideChoice:7,returnToGuide:true,phase:'playing'});
  assert(resumed.nodes.bgGuide.open&&resumed.nodes.bgDevice.textContent.includes('允许后台活动'));
  assert(resumed.nodes.bgProfile.selectedIndex===7);
  resumed.env.homePage();resumed.env.refresh();
  assert(!resumed.nodes.bgGuide.open);
  assert.deepStrictEqual(resumed.calls,[['guideSeen',0]]);
}
console.log('PASS settings round-trip on WebView recreation during both engines');
