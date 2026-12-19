import {mkdirSync,writeFileSync} from 'node:fs';
const shift={start:8*3600,end:17*3600-30*60}; // final 30 mins reserved for admin outside the route
let state=20261219;
const random=()=>{state=(Math.imul(state,1664525)+1013904223)>>>0;return state/2**32;};
const anchor={lat:10.84,lon:106.62};
const make=(name,total,rural,mode)=>{
  const start=rural?{lat:14.05,lon:109.02}:anchor;
  const centers=rural?[[0,0],[0.11,-0.045],[-0.09,-0.01]]:[[0.004,0.012],[-0.02,0.005],[0.01,-0.015]];
  return {planningDate:'2026-12-19',start,end:start,shift,rest:{location:start,window:{start:12*3600,end:13*3600},seconds:3600},mode,profile:rural?'RURAL':'URBAN',maxVisits:total,solveSeconds:3,tasks:Array.from({length:total},(_,i)=>{
    const [a,b]=centers[i%centers.length],radius=rural?0.018:0.008;
    return {id:`${name}-${String(i+1).padStart(2,'0')}`,location:{lat:Number((start.lat+a+(random()-.5)*radius).toFixed(6)),lon:Number((start.lon+b+(random()-.5)*radius).toFixed(6))},eligible:i!==total-1,locationVerified:i!==total-2,mandatory:false,priority:Math.round(random()*100),serviceSeconds:1200,window:i%7===0?{start:9*3600,end:11*3600}:{...shift}};
  })};
};
mkdirSync('fixtures',{recursive:true});
for(const [name,total,rural] of [['urban-30',30,false],['urban-50',50,false],['rural-20',20,true],['rural-30',30,true]]){
  writeFileSync(`fixtures/${name}.json`,JSON.stringify(make(name,total,rural,'MOTORCYCLE'),null,2)+'\n');
}
