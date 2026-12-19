import {readFileSync,mkdirSync,writeFileSync} from 'node:fs';
const base=process.env.API_BASE_URL||'http://127.0.0.1:8080';
const profiles=['TIME','DISTANCE','COVERAGE','URBAN','RURAL','BALANCED'];
const fixtures=process.argv.slice(2).length?process.argv.slice(2):['urban-30','rural-20'];
const results=[];
for(const name of fixtures){
  if(!/^[a-z0-9-]+$/.test(name))throw new Error('Invalid fixture name');
  const source=JSON.parse(readFileSync(`fixtures/${name}.json`,'utf8'));
  for(const profile of profiles){
    for(const method of ['baseline','optimize']){
      const r=await fetch(`${base}/api/v1/schedule/${method}?includeRoute=false`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({...source,profile}),signal:AbortSignal.timeout(120_000)});
      if(!r.ok)throw new Error(`${method} ${r.status}`);
      const result=await r.json();
      results.push({fixture:name,profile,method:result.method,provider:result.provider,graphVersion:result.graphVersion,status:result.status,elapsedMillis:result.elapsedMillis,...result.metrics});
    }
  }
}
mkdirSync('benchmark-results',{recursive:true});
writeFileSync('benchmark-results/results.json',JSON.stringify(results,null,2)+'\n');
console.table(results.map(({fixture,profile,method,status,scheduled,travelSeconds,distanceMeters,objectiveCost,elapsedMillis})=>({fixture,profile,method,status,scheduled,travelSeconds,distanceMeters,objectiveCost,elapsedMillis})));
