import http from 'node:http';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {randomBytes} from 'node:crypto';
import {worker,environment} from './local-runtime.mjs';

const directory=path.join(os.homedir(),'.tunisian-prayer-times','local-mosque-reports');
fs.mkdirSync(directory,{recursive:true,mode:0o700});
const keyFile=path.join(directory,'review.key');
if(!fs.existsSync(keyFile))fs.writeFileSync(keyFile,randomBytes(48).toString('base64url'),{flag:'wx',mode:0o600});
const env=environment(fs.readFileSync(keyFile,'utf8').trim(),directory);
const server=http.createServer(async(req,res)=>{
  try{
    const origin='http://127.0.0.1:8788';
    const u=new URL(req.url,origin);
    if(u.origin!==origin){res.writeHead(400);res.end();return}
    const method=req.method;
    const request=new Request(u,{method,headers:req.headers,...(['GET','HEAD'].includes(method)?{}:{body:req,duplex:'half'})});
    const reply=await worker.fetch(request,env);
    res.writeHead(reply.status,Object.fromEntries(reply.headers));res.end(Buffer.from(await reply.arrayBuffer()));
  }catch{res.writeHead(503);res.end()}
});
server.listen(8788,'127.0.0.1',()=>console.log('Local dashboard http://127.0.0.1:8788/dashboard · reviewer key in '+keyFile));
