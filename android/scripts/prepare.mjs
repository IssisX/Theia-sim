import fs from 'node:fs';
import {nativeShader} from './patch-shaders.mjs';
import {nativePhysics} from './patch-physics.mjs';
import path from 'node:path';
import os from 'node:os';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const dest = path.resolve(process.argv[2] || path.join(root, 'app/build/generated/theia-assets'));
const sha = 'd9aa864e747240322a86575bdace3faf64d7681d';
const upstream = process.env.THEIA_UPSTREAM ? path.resolve(process.env.THEIA_UPSTREAM) : path.join(root,'.upstream');
function run(cmd,args,cwd=root){const r=spawnSync(cmd,args,{cwd,stdio:'inherit',shell:process.platform==='win32'&&cmd==='npx'});if(r.status!==0)throw Error(`${cmd} failed: ${r.error||r.status}`);}
function get(args){const r=spawnSync('git',args,{cwd:upstream,encoding:'utf8'});if(r.status!==0)throw Error(r.stderr);return r.stdout;}
if(!fs.existsSync(path.join(upstream,'.git'))){if(process.env.THEIA_UPSTREAM)throw Error('THEIA_UPSTREAM must be a Git checkout');run('git',['clone','--no-checkout','https://github.com/IssisX/Theia-sim.git',upstream]);}
if(spawnSync('git',['cat-file','-e',`${sha}^{commit}`],{cwd:upstream}).status!==0)run('git',['fetch','origin',sha],upstream);
const temp=fs.mkdtempSync(path.join(os.tmpdir(),'theia-native-'));
try {
 const paths=['src/sim/types.ts','src/sim/prng.ts','src/sim/physicsEngine.ts','src/sim/replayStore.ts','src/renderer/webglRenderer.ts'];
 for(const p of paths){const dst=path.join(temp,p);fs.mkdirSync(path.dirname(dst),{recursive:true});fs.writeFileSync(dst,get(['show',`${sha}:${p}`]));}
 const baseline=path.join(temp,'baseline');
 const out=path.join(temp,'compiled');
 run(process.env.THEIA_TSC||'npx',[...(process.env.THEIA_TSC?[]:['--yes','--package','typescript@5.8.3','tsc']),'--module','commonjs','--target','es2022','--useDefineForClassFields','false','--skipLibCheck','--outDir',baseline,...paths.filter(p=>p.startsWith('src/sim/')).map(p=>path.join(temp,p))]);
 const physicsFile=path.join(temp,'src/sim/physicsEngine.ts');fs.writeFileSync(physicsFile,nativePhysics(fs.readFileSync(physicsFile,'utf8')));
 run(process.env.THEIA_TSC||'npx',[...(process.env.THEIA_TSC?[]:['--yes','--package','typescript@5.8.3','tsc']),'--module','commonjs','--target','es2022','--useDefineForClassFields','false','--skipLibCheck','--outDir',out,...paths.filter(p=>p.startsWith('src/sim/')).map(p=>path.join(temp,p))]);
 fs.mkdirSync(path.join(dest,'shaders'),{recursive:true});
 const renderer=fs.readFileSync(path.join(temp,'src/renderer/webglRenderer.ts'),'utf8');
 const names=['FULLSCREEN_VERT','BACKDROP_FRAG','FLUID_VERT','FLUID_FRAG','SPARK_VERT','SPARK_FRAG','BLOOM_EXTRACT_FRAG','BLUR_FRAG','COMPOSITE_FRAG'];
 for(const name of names){const match=renderer.match(new RegExp('const '+name+' = `([\\s\\S]*?)`;'));if(!match||!match[1].startsWith('#version 300 es')||match[1].includes('${'))throw Error('Shader extraction failed: '+name);fs.writeFileSync(path.join(dest,'shaders',name+'.glsl'),nativeShader(name,match[1]));}
 const modules=['types','prng','physicsEngine','replayStore'];
 const bodyFor=(dir)=>modules.map(name=>`define('./${name}',function(require,module,exports){\n${fs.readFileSync(path.join(dir,name+'.js'),'utf8')}\n});`).join('\n');
 const bundleFor=(body)=>`(function(){const registry=Object.create(null),cache=Object.create(null);function define(n,f){registry[n]=f;}function require(n){if(cache[n])return cache[n].exports;if(!registry[n])throw Error('Missing module '+n);const m={exports:{}};cache[n]=m;registry[n](require,m,m.exports);return m.exports;}\n${body}\n${fs.readFileSync(path.join(root,'bridge/bridge.js'),'utf8')}\n})();`;
 const bundle=bundleFor(bodyFor(out));
 const baselineFile=path.join(temp,'baseline.js');fs.writeFileSync(baselineFile,bundleFor(bodyFor(baseline)));
 fs.writeFileSync(path.join(dest,'simulation.js'),bundle);fs.writeFileSync(path.join(dest,'upstream.txt'),sha+'\n');
 run(process.execPath,[path.join(root,'scripts/verify.mjs'),dest]);
 run(process.execPath,[path.join(root,'scripts/verify-performance.mjs'),baselineFile,path.join(dest,'simulation.js')]);
 console.log('Pinned upstream physics, nine native shader assets, and bridge prepared: '+sha);
} finally {fs.rmSync(temp,{recursive:true,force:true});}
