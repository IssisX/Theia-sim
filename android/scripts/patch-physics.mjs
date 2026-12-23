// Exact arithmetic reuse: both traversals visit the same nodes in the same
// order, using identical positions and softening. Cache only the final force pass.
function one(s,a,b){if(s.split(a).length!==2)throw Error('Physics optimization anchor mismatch: '+a.slice(0,90));return s.replace(a,b);}
export function nativePhysics(source){
 let s=source;
 s=one(s,'  private readonly oStack = new Int32Array(512);','  private readonly oStack = new Int32Array(512);\n  private cachedPotential: number | undefined;');
 s=one(s,'  computeForces(dt: number, heatEnabled: boolean): void {','  computeForces(dt: number, heatEnabled: boolean, cachePotential = false): void {\n    this.cachedPotential = undefined;');
 s=one(s,'    this.buildOctree();\n','    this.buildOctree();\n    let cachedPE = 0;\n');
 s=one(s,'      let fx = 0, fy = 0, fz = 0;','      let fx = 0, fy = 0, fz = 0;\n      let pot = 0;');
 s=one(s,'          const invD = 1.0 / Math.sqrt(d2);','          const distance = Math.sqrt(d2);\n          const invD = 1.0 / distance;\n          if (cachePotential) pot -= (G_CONST * nm) / distance;');
 s=one(s,'      this.ax[i] = fx;\n      this.ay[i] = fy;\n      this.az[i] = fz;\n    }','      this.ax[i] = fx;\n      this.ay[i] = fy;\n      this.az[i] = fz;\n      if (cachePotential) cachedPE += 0.5 * this.m[i] * pot;\n    }\n    if (cachePotential) this.cachedPotential = cachedPE;');
 s=one(s,'  computeConservedQuantities():','  computeConservedQuantities(reusePotential = false):');
 s=one(s,'    let KE = 0, PE = 0;','    const reuse = reusePotential && this.cachedPotential !== undefined;\n    let KE = 0, PE = reuse ? this.cachedPotential! : 0;');
 s=one(s,'      let pot = 0;\n      let sp = 0;\n      this.oStack[sp++] = 0;\n      while (sp > 0) {','      if (reuse) continue;\n      let pot = 0;\n      let sp = 0;\n      this.oStack[sp++] = 0;\n      while (sp > 0) {');
 s=one(s,'  stepSubstep(dt: number): void {','  stepSubstep(dt: number, cachePotential = false): void {');
 s=one(s,'    this.computeForces(dt, true);','    this.computeForces(dt, true, cachePotential);');
 s=one(s,'      this.stepSubstep(subDt);','      this.stepSubstep(subDt, s === subSteps - 1);');
 s=one(s,'  updateTelemetry(): TelemetryData {','  updateTelemetry(reusePotential = false): TelemetryData {');
 s=one(s,'    const cons = this.computeConservedQuantities();\n    const invN = 100 / N;','    const cons = this.computeConservedQuantities(reusePotential);\n    const invN = 100 / N;');
 s=one(s,'  restoreSnapshot(snap: ReplaySnapshot, recomputeForces = false): void {','  restoreSnapshot(snap: ReplaySnapshot, recomputeForces = false): void {\n    this.cachedPotential = undefined;');
 return s;
}
