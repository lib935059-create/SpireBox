const fs=require('fs'),assert=require('assert'),vm=require('vm');
const html=fs.readFileSync('dual/live-apk/assets/app.html','utf8');
const nodes={},buttons=[];
function add(id){return nodes[id]={style:{},classList:{toggle(k,v){this[k]=v}},setAttribute(){},appendChild(){},append(){}}}
for(const m of html.matchAll(/id="([a-zA-Z0-9]+)"/g))add(m[1]);
for(let i=0;i<6;i++){add('role'+i);add('btn'+i)}
for(let i=0;i<3;i++)buttons.push(add('_'+i));
const data={tower:1,installed:[],phase:"off",paired:true},calls=[];
const env={Box:{get:()=>JSON.stringify(data),act:(...x)=>calls.push(x)},document:{getElementById:i=>nodes[i],querySelectorAll:s=>s=='#pilot button'?buttons:[],createElement:()=>add('tmp')},setTimeout(){},setInterval(){},window:{}};
vm.createContext(env);
vm.runInContext(html.split('<script>')[1].split('</script>')[0],env)
assert(!nodes.asc&&!nodes.heart&&buttons.every(x=>x.disabled));
for(let mode=0;mode<3;mode++){
 Object.assign(data,{tower:1,phase:'playing',floor:17,ascension:20,online:1,synced:true,mode,live:true,running:true,hint:'防御'});env.refresh();
 assert(nodes.version.textContent.includes('A20')&&buttons[mode].classList.on&&!buttons[mode].disabled);
 vm.runInContext(html.match(/id="pilot">(.+?)<\/div>/)[1].split('onclick="')[mode+1].split('"')[0],env);
 assert.deepStrictEqual(calls.pop(),['mode',mode]);
}
data.tower=2;data.target="1.9.0";env.refresh();
assert(nodes.badge.textContent.includes('0.115.0'));
console.log("Dashboard JavaScript mocked DOM: offline, three modes, tower switch PASS");
