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
 const data={tower:1,installed:[],phase:"off",paired:true,guideSeen:false,vivo:true,...extra};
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
const generic=dashboard({tower:2,vivo:false,target:'1.9.0'});
assert(generic.nodes.bgGuide.open&&generic.nodes.bgSteps.textContent.includes('不限制'));
assert(generic.env.homePage()&&!generic.nodes.bgGuide.open);
for(const tower of [1,2]){
 const active=dashboard({tower,running:true,live:tower===1,phase:'playing'});
 assert(!active.nodes.bgGuide.open);
 active.click('backgroundHelp');
 assert(active.nodes.bgGuide.open);
 active.click('openSettings');
 assert.deepStrictEqual(active.calls,[['battery',0]]);
 assert(!active.nodes.bgGuide.open);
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
