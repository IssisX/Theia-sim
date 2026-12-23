import fs from 'node:fs';import vm from 'node:vm';import assert from 'node:assert/strict';import {performance} from 'node:perf_hooks';
const load=p=>{let c=vm.createContext({console});vm.runInContext(fs.readFileSync(p,'utf8'),c);return c.theia;};
const old=load(process.argv[2]),fast=load(process.argv[3]);
function equal(a,b,label){assert.equal(a.length,b.length,label);for(let i=0;i<a.length;i++)assert.equal(a[i],b[i],label+' float '+i);}
let steps=0;
for(const p of ['theia','synestia','grazing','headon','equalmass','double']){
 equal(old.reset(p,undefined,undefined,undefined,600,1337),fast.reset(p,undefined,undefined,undefined,600,1337),p+' reset');
 const count=p==='theia'?160:45;
 for(let i=0;i<count;i++){equal(old.advance(.036),fast.advance(.036),p+' step '+i);steps++;}
 equal(old.seek(0),fast.seek(0),p+' rewind');equal(old.advance(.036),fast.advance(.036),p+' branch');
}
console.log('PASS exact native solver parity: '+steps+' steps, six presets, rewind and branch; every packed float matches original.');
function bench(e){e.reset('theia',45,1.04,.15,1200,1337);for(let i=0;i<8;i++)e.advance(.036);const t=performance.now();for(let i=0;i<24;i++)e.advance(.036);return performance.now()-t;}
let a=[],b=[];for(let k=0;k<3;k++){if(k%2){b.push(bench(fast));a.push(bench(old));}else{a.push(bench(old));b.push(bench(fast));}}
const median=x=>x.sort((a,b)=>a-b)[1];const orig=median(a),opt=median(b);
console.log('PERF original '+orig.toFixed(1)+' ms / optimized '+opt.toFixed(1)+' ms for 24 fixed steps at 1200 particles; '+(orig/opt).toFixed(2)+'x throughput (host Node, not Fold6).');
