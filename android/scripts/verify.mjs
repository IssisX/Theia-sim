import fs from 'node:fs';import path from 'node:path';import vm from 'node:vm';import assert from 'node:assert/strict';
const dest=process.argv[2];const ctx=vm.createContext({console});vm.runInContext(fs.readFileSync(path.join(dest,'simulation.js'),'utf8'),ctx);
const a=ctx.theia.reset('theia',45,1.04,.15,600,1337), b=ctx.theia.reset('theia',45,1.04,.15,600,1337);
assert.equal(a.length,b.length);assert.deepEqual(Array.from(a),Array.from(b));assert.ok(a[0]>=550);assert.equal(a[2],0);assert.equal(a.length,32+a[0]*12+a[1]*5);
let c;for(let i=0;i<45;i++){c=ctx.theia.advance(.036);assert.equal(c.length,32+c[0]*12+c[1]*5);assert.ok(Array.from(c).every(Number.isFinite));}
assert.ok(c[2]>0);assert.ok(c[15]>2);const exact=ctx.theia.seekLatest();assert.equal(exact[2],c[2]);assert.equal(exact[28],1);assert.equal(exact[14],exact[15]-1);const t=ctx.theia.seek(0);assert.equal(t[2],0);const branched=ctx.theia.advance(.036);assert.ok(branched[2]>0);assert.ok(branched[2]<c[2]);assert.ok(branched[15]<c[15]);
for(const p of ['synestia','grazing','headon','equalmass','double']){const s=ctx.theia.reset(p,undefined,undefined,undefined,600,1337);assert.ok(s[0]>0);assert.ok(Array.from(s).every(Number.isFinite));}
console.log('Bridge checks passed: deterministic reset, 45 steps, packed lengths, finite values, replay branch, six presets.');

const defaults=ctx.theia.reset("theia",45,1.04,.15,600,1337,.32,.18,1.0,1.1);assert.deepEqual(Array.from(defaults),Array.from(a));const custom=ctx.theia.reset("theia",45,1.04,.15,600,1337,.42,.61,1.45,1.7);assert.notDeepEqual(Array.from(custom),Array.from(a));const next=ctx.theia.advance(.036);assert.ok(Array.from(next).every(Number.isFinite));console.log("Advanced-input integration: explicit defaults reproduce the original frame; non-default composition and spin change the real solver state; custom solver coefficients advance with finite results.");
