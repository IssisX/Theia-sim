// Native shader improvements, applied to the exact pinned upstream source.
// Each anchored replacement must match once; a changed upstream is a build error.
function one(s, old, next){if(s.split(old).length!==2)throw Error('Shader anchor mismatch: '+old.slice(0,100));return s.replace(old,next);}
export function nativeShader(name,source){
 let s=source;
 // GLSL specifies undefined results for reversed smoothstep edges. Restore their intended inverse.
 s=s.replace(/smoothstep\((\d+\.\d+),\s*(\d+\.\d+),\s*([^;\n]+?)\)/g,(whole,a,b,x)=>Number(a)>Number(b)?`(1.0 - smoothstep(${b}, ${a}, ${x}))`:whole);
 if(name==='FLUID_VERT'){
  s=one(s,'in vec3 aPos;','in vec3 aPosTo;');
  s=one(s,'in vec4 aPhys;','in vec4 aPhysTo;');
  s=one(s,'in vec4 aEnergy;','in vec4 aEnergyTo;');
  s=one(s,'uniform float uIs3D;',`layout(location = 4) in vec3 aPosFrom;
layout(location = 5) in vec4 aPhysFrom;
layout(location = 6) in vec4 aEnergyFrom;
uniform float uInterpolation;
uniform float uIs3D;`);
  s=one(s,'void main() {',`void main() {
  float blend = clamp(uInterpolation, 0.0, 1.0);
  vec3 aPos = mix(aPosFrom, aPosTo, blend);
  vec4 aPhys = vec4(mix(aPhysFrom.xyz, aPhysTo.xyz, blend), aPhysTo.w);
  vec4 aEnergy = vec4(blend < 0.5 ? aEnergyFrom.x : aEnergyTo.x, mix(aEnergyFrom.yzw, aEnergyTo.yzw, blend));`);
  s=one(s,'out float vDepthStep;', 'out vec2 vLocalUv;\nout float vDepthStep;');
  s=one(s,'  vWorldPos = aPos;',`  // Four vertices per particle: no driver-dependent GL_POINT_SIZE cap or clipped center.\n  vec2 corner = vec2((gl_VertexID & 1) != 0 ? 1.0 : -1.0, (gl_VertexID & 2) != 0 ? 1.0 : -1.0);\n  vLocalUv = vec2(corner.x, -corner.y) * 0.5 + 0.5;\n  float pointDiameter = 0.0;\n  vWorldPos = aPos;`);
  s=s.replaceAll('      gl_PointSize = 0.0;','').replaceAll('    gl_PointSize = 0.0;','');
  s=one(s,'    float maxPx = uSoftware > 0.5 ? 28.0 : 42.0;\n    gl_PointSize = clamp(px * uDpr, 3.0 * uDpr, maxPx * uDpr);\n    vDepthStep = (baseWorld * 0.46) / (uIs3D < 0.5 ? 16.0 : 67.5);',`    pointDiameter = max(1.5, px * uDpr);\n    vDepthStep = vWorldRadius * (uIs3D < 0.5 ? 0.03 : 1.0 / 135.0);`);
  s=one(s,'    float maxPx = uSoftware > 0.5 ? 22.0 : 34.0;\n    gl_PointSize = clamp(px * uDpr, 4.0 * uDpr, maxPx * uDpr);', '    pointDiameter = max(1.5, px * uDpr);');
  s=one(s,'    gl_Position.z -= 0.0018;\n  }\n}', '    gl_Position.z -= 0.0018;\n  }\n  gl_Position.xy += corner * pointDiameter / (uViewport * uDpr);\n}');
 }
 if(name==='FLUID_FRAG'){
  s=one(s,'in float vDepthStep;','in float vDepthStep;\nin vec2 vLocalUv;\nuniform float uCinema;\nuniform vec4 uImpactLight;');
  s=one(s,'vec2 uv = gl_PointCoord * 2.0 - 1.0;', 'vec2 uv = vLocalUv * 2.0 - 1.0;');
  s=one(s,'  if (uPass > 0.5) {','  if (uPass > 0.5) {\n    gl_FragDepth = gl_FragCoord.z;');
  s=one(s,'  vec3 Lkey = normalize(vec3(-0.64, 0.48, 0.60));','  vec3 Lkey = uCinema > 0.5 ? normalize(worldToView(normalize(vec3(-0.85, 0.32, 0.48)))) : normalize(vec3(-0.64, 0.48, 0.60));');
  s=one(s,'  if (uVisMode < 0.5) {\n    // MODE 0:',`  if (uCinema > 0.5 && uVisMode < 0.5) {
    // Visual-only cinematic illumination; no change to material state or forces.
    // Use actual enthalpy-derived temperature, material, density, and shock fields.
    float melt = smoothstep(1400.0, 3100.0, tempK);
    float heat = smoothstep(1000.0, 6200.0, tempK);
    float crack = crustFissure(fragWorldPos);
    float fine = 0.5 + 0.5 * sin(fragWorldPos.x * 41.0 + sin(fragWorldPos.y * 29.0 + fragWorldPos.z * 20.0));
    float veins = smoothstep(0.27, 0.82, crack * (0.8 + 0.2*fine));
    float molten = clamp(veins * (0.35 + 0.60*melt) + smoothstep(2200.0, 5200.0, tempK)*0.85,0.0,1.0);
    vec3 rock = mix(vec3(0.024,0.027,0.034),vec3(0.23,0.175,0.135),ndl) * (0.76 + 0.35*fine);
    vec3 glow = blackbodyHDR(max(tempK, 500.0)) * (0.23 + 0.80*heat);
    if(matId < 0.5) {
      float spec = pow(max(0.0,dot(reflect(-Lkey,N),vec3(0.0,0.0,1.0))),18.0);
      finalCol = mix(vec3(0.07,0.079,0.094)*(0.25+ndl), glow, melt) + vec3(0.63,0.53,0.43)*spec*0.28;
    } else if(matId > 1.5) {
      finalCol = mix(vec3(0.045,0.13,0.24)*(0.35+ndl),glow,melt);
    } else {
      finalCol = mix(rock,glow,molten) + vec3(0.12,0.052,0.025)*fresnel*(0.3+heat);
    }
    // A moving radiant source is calculated from the solver's actual hot shock particles.
    vec3 lightDelta = uImpactLight.xyz-fragWorldPos;
    float lightR2 = dot(lightDelta,lightDelta);
    vec3 lightDir = worldToView(lightDelta * inversesqrt(max(0.001,lightR2)));
    float incident = max(0.0,dot(N,lightDir));
    float irradiance = uImpactLight.w/(0.22+lightR2);
    finalCol += vec3(1.0,0.46,0.13)*incident*min(1.7,irradiance)*(0.28+0.72*denseMask);
    finalCol += blackbodyHDR(max(tempK, 3800.0))*smoothstep(0.12,1.05,shock)*0.40;
    finalCol += vec3(0.62,0.17,0.026)*smoothstep(0.18,1.1,shear)*0.45;
    if(vCutEdge > 0.5) finalCol=mix(finalCol,blackbodyHDR(max(tempK,2000.0)),0.45);
  } else if (uVisMode < 0.5) {
    // MODE 0:`);
 }
 if(name==='COMPOSITE_FRAG'){
  s=one(s,'uniform float uBloomStrength;', 'uniform float uBloomStrength;\nuniform sampler2D uWideBloom;\nuniform float uCinema;\nuniform vec2 uPixel;');
  s=one(s,'void main() {\n  vec3 hdr = texture(uScene, vUv).rgb;',`float luma(vec3 c){return dot(c,vec3(0.299,0.587,0.114));}
// Edge-adaptive resolve: samples along, not across, high-contrast geometry.
vec3 resolveScene(vec2 uv){
  vec3 m=texture(uScene,uv).rgb;
  float a=luma(texture(uScene,uv+uPixel*vec2(-1.0,-1.0)).rgb);
  float b=luma(texture(uScene,uv+uPixel*vec2( 1.0,-1.0)).rgb);
  float c=luma(texture(uScene,uv+uPixel*vec2(-1.0, 1.0)).rgb);
  float d=luma(texture(uScene,uv+uPixel*vec2( 1.0, 1.0)).rgb);
  float mid=luma(m),lo=min(mid,min(min(a,b),min(c,d))),hi=max(mid,max(max(a,b),max(c,d)));
  if(hi-lo<max(0.035,hi*0.10))return m;
  vec2 dir=vec2(-((a+b)-(c+d)),(a+c)-(b+d));
  float reduce=max((a+b+c+d)*0.03125,0.015);
  dir=clamp(dir/(min(abs(dir.x),abs(dir.y))+reduce),vec2(-4.0),vec2(4.0))*uPixel;
  vec3 p=0.5*(texture(uScene,uv-dir/6.0).rgb+texture(uScene,uv+dir/6.0).rgb);
  return mix(m,p,0.72);
}
void main() {
  vec3 hdr = uCinema > 0.5 ? resolveScene(vUv) : texture(uScene, vUv).rgb;`);
  s=one(s,'  vec3 col = hdr + bloom * uBloomStrength;', '  vec3 wide = texture(uWideBloom, vUv).rgb;\n  vec3 col = hdr + bloom * uBloomStrength + wide * uBloomStrength * uCinema * 0.42;');
  s=one(s,'  col = pow(col, vec3(0.96));', '  col = pow(col, vec3(mix(0.96,0.85,uCinema)));\n  // Small display-space dither prevents visible tone-map banding in dark space.\n  float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy,vec2(0.06711056,0.00583715))))-0.5;\n  col = clamp(col + dither/255.0,0.0,1.0);');
 }
 return s;
}
