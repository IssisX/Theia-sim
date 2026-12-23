// Embedded V8; no browser, no DOM, no network. One simulation authority.
const {PlanetaryPhysicsEngine} = require('./physicsEngine');
const {SCENARIO_PRESETS,MAX_PARTICLES,MAX_TRACERS} = require('./types');
const {ExperimentRecorder} = require('./replayStore');
let engine, recorder, frame=0, replaying=false, lastSnap=0;
const HEADER=32;
const pack = new Float32Array(HEADER + MAX_PARTICLES*12 + MAX_TRACERS*10);
function reset(preset='theia', angle, velocity, mass, count=1200, seed=1337, coreFrac, earthSpin, eosStiffness=1.0, viscosity=1.1){
 const p=SCENARIO_PRESETS[preset]; if(!p)throw Error('Invalid preset');
 engine=new PlanetaryPhysicsEngine({preset,seed,targetN:count,angle:angle??p.angle,vel:velocity??p.vel,massRatio:mass??p.massRatio,coreFrac:coreFrac??p.coreFrac,earthSpin:earthSpin??p.earthSpin,eosStiffness,viscosity});
 recorder=new ExperimentRecorder(); recorder.pushSnapshot(engine.captureSnapshot()); frame=0; replaying=false; lastSnap=engine.simTime;
 return snapshot();
}
function advance(dt){
 if(replaying){const i=recorder.currentIdx;engine.restoreSnapshot(recorder.snapshots[i],true);recorder.truncateAfter(i);lastSnap=engine.simTime;replaying=false;}
 const ev=engine.advanceFrame(dt); frame++; engine.updateTelemetry(true);
 if(engine.simTime-lastSnap>=recorder.snapInterval||ev.shockTriggered){recorder.pushSnapshot(engine.captureSnapshot());lastSnap=engine.simTime;}
 return snapshot();
}
function seek(index){if(!replaying&&engine.simTime>lastSnap){recorder.pushSnapshot(engine.captureSnapshot());lastSnap=engine.simTime;}const i=Math.max(0,Math.min(recorder.snapshots.length-1,index|0));recorder.currentIdx=i;engine.restoreSnapshot(recorder.snapshots[i],false);replaying=true;return snapshot();}
function seekLatest(){if(!replaying&&engine.simTime>lastSnap){recorder.pushSnapshot(engine.captureSnapshot());lastSnap=engine.simTime;}return seek(recorder.snapshots.length-1);}
function snapshot(){
 const t=engine.telemetry, n=engine.N; let sparks=0;
 pack.fill(0,0,HEADER);
 pack.set([n,0,engine.simTime,t.simTimeHr,t.peakTempK,t.peakPressureGPa,t.diskMassML,t.escapingPct,t.lDriftPct,t.eDriftPct,t.earthX,t.earthY,t.earthZ,t.earthR,recorder.currentIdx,recorder.snapshots.length,t.diskIronPct,t.vaporPct,t.earthMass,t.angMomLEM],0);
 if(engine.simTime<0.01){for(let i=0;i<2;i++){const b=engine.stagedBodies[i];if(b)pack.set([b.x,b.y,b.z,b.radius],20+i*4);}}
 else pack.set([t.earthX,t.earthY,t.earthZ,Math.max(.8,t.earthR)],20);
 pack[28]=replaying?1:0;
 pack[29]=lastSnap;
 let o=HEADER;
 for(let i=0;i<n;i++,o+=12){pack[o]=engine.x[i];pack[o+1]=engine.y[i];pack[o+2]=engine.z[i];pack[o+3]=engine.temp[i];pack[o+4]=engine.rho[i];pack[o+5]=Math.hypot(engine.vx[i]-t.earthVx,engine.vy[i]-t.earthVy,engine.vz[i]-t.earthVz);pack[o+6]=engine.mat[i];pack[o+7]=engine.phase[i];pack[o+8]=engine.shockHeat[i];pack[o+9]=engine.compressWave[i];pack[o+10]=engine.shearFlux[i];pack[o+11]=engine.bodyTag[i];}
 for(let k=0;k<(replaying?0:engine.tracerCount);k++){const life=engine.tracerLife[k];if(life<=0)continue;const x=engine.tracerX[k],y=engine.tracerY[k],z=engine.tracerZ[k],T=engine.tracerTemp[k];pack.set([x,y,z,T,Math.max(0,Math.min(1,life/Math.max(.1,engine.tracerMaxLife[k]))),x-engine.tracerVx[k]*.08,y-engine.tracerVy[k]*.08,z-engine.tracerVz[k]*.08,T*.65,0],o);o+=10;sparks+=2;}
 pack[1]=sparks;return pack.slice(0,o);
}
globalThis.theia={reset,advance,seek,seekLatest,snapshot};
