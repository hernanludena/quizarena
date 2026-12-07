import { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './style.css';
import { initAuth } from './auth';
import type { User } from 'oidc-client-ts';
type Question={id:string;text:string;options:string[]};
type Quiz={id:string;title:string;questions:Question[]};
type Attempt={id:string;setId:string;startedAt:number;expiresAt:number;status:'STARTED'|'EXPIRED'|'COMPLETED';correct:number|null;total:number|null;durationMs:number|null};
type View={attempt:Attempt;serverNow:number};
type Entry={player:string;correct:number;total:number;durationMs:number};
type Page={entries:Entry[];nextCursor:string|null};
let currentUser:User|null=null;
async function api<T>(path:string,method='GET',body?:unknown):Promise<T>{
 const r=await fetch('/api'+path,{method,headers:{'Authorization':'Bearer '+(currentUser?.access_token??''),...(body===undefined?{}:{'Content-Type':'application/json'})},body:body===undefined?undefined:JSON.stringify(body)});
 if(!r.ok)throw new Error('API '+r.status+(r.status===409?' · intento vencido o conflicto; recupera el intento antes de continuar':''));
 return r.json() as Promise<T>;
}
function App({logout}:{logout:()=>Promise<void>}){
 const [quiz,setQuiz]=useState<Quiz|null>(null),[attempt,setAttempt]=useState<Attempt|null>(null),[offset,setOffset]=useState(0),[now,setNow]=useState(Date.now()),[answers,setAnswers]=useState<Record<string,number>>({}),[page,setPage]=useState<Page|null>(null),[error,setError]=useState(''),[rankError,setRankError]=useState(''),[busy,setBusy]=useState(false);
 const [pendingId,setPendingId]=useState<string|null>(null);
 const [history,setHistory]=useState<{items:Attempt[];nextCursor:string|null}|null>(null),[historyError,setHistoryError]=useState('');
 async function loadHistory(cursor?:string){try{setHistoryError('');setHistory(await api<{items:Attempt[];nextCursor:string|null}>('/attempts'+(cursor?'?cursor='+encodeURIComponent(cursor):'')))}catch(e){setHistoryError(String(e))}}
 function accept(v:View){setAttempt(v.attempt);setOffset(v.serverNow-Date.now());setNow(Date.now());setPendingId(v.attempt.id)}
 async function loadRank(setId:string,cursor?:string){try{setRankError('');setPage(await api<Page>('/leaderboard?setId='+encodeURIComponent(setId)+(cursor?'&cursor='+encodeURIComponent(cursor):'')))}catch(e){setRankError(String(e))}}
 useEffect(()=>{let active=true;async function load(){try{const qs=await api<Quiz[]>('/sets');if(!active)return;const q=qs[0];if(!q)return;setQuiz(q);const id=localStorage.getItem('quiz-attempt-'+currentUser?.profile.sub+'-'+q.id);if(id){setPendingId(id);try{const v=await api<View>('/attempts/'+id);if(active)accept(v)}catch{ /* retain same ID for idempotent start retry */ }}if(active)void loadRank(q.id)}catch(e){if(active)setError(String(e))}}void load();return()=>{active=false}},[]);
 useEffect(()=>{const i=window.setInterval(()=>setNow(Date.now()),250);return()=>window.clearInterval(i)},[]);
 async function start(fresh=false){if(!quiz||busy)return;setBusy(true);setError('');const id=fresh||!pendingId?crypto.randomUUID():pendingId;setPendingId(id);localStorage.setItem('quiz-attempt-'+currentUser?.profile.sub+'-'+quiz.id,id);try{accept(await api<View>('/attempts','POST',{attemptId:id,setId:quiz.id}));setAnswers({})}catch(e){setError(String(e))}finally{setBusy(false)}}
 async function recover(){if(!pendingId||busy)return;setBusy(true);setError('');try{accept(await api<View>('/attempts/'+pendingId))}catch(e){setError(String(e))}finally{setBusy(false)}}
 async function submit(){if(!attempt||!quiz||busy)return;setBusy(true);setError('');try{accept(await api<View>('/attempts/'+attempt.id+'/submit','POST',{answers}));void loadRank(quiz.id)}catch(e){setError(String(e))}finally{setBusy(false)}}
 const remaining=attempt?Math.max(0,Math.ceil((attempt.expiresAt-now-offset)/1000)):0;
 const active=attempt?.status==='STARTED'&&remaining>0;
 return <main><header><span className="eyebrow">AWS SERVERLESS LAB</span><h1>Quiz Arena</h1><p>Demuestra tus conocimientos de arquitectura cloud.</p></header>
 <p className="notice">Sesión autenticada · Ranking de laboratorio</p><button onClick={()=>void logout()}>Cerrar sesión</button>
 {error&&<p role="alert">{error} {pendingId&&<button disabled={busy} onClick={()=>void recover()}>Recuperar intento</button>}</p>}
 {!quiz?<p>Cargando cuestionario…</p>:<><section><h2>{quiz.title}</h2>
 {!attempt?<button disabled={busy} onClick={()=>void start()}>Iniciar quiz (120 s)</button>:active?<><p role="timer">Tiempo restante: {remaining} s · {Object.keys(answers).length}/{quiz.questions.length}</p>
 {quiz.questions.map(q=><fieldset key={q.id} disabled={busy}><legend>{q.text}</legend>{q.options.map((option,i)=><label key={i}><input type="radio" name={q.id} checked={answers[q.id]===i} onChange={()=>setAnswers(a=>({...a,[q.id]:i}))}/>{option}</label>)}</fieldset>)}
 <button disabled={busy||quiz.questions.some(q=>answers[q.id]===undefined)} onClick={()=>void submit()}>Enviar respuestas</button></>:<><h3>{attempt.status==='COMPLETED'?'Resultado: '+attempt.correct+' / '+attempt.total:'Tiempo agotado'}</h3><button disabled={busy} onClick={()=>void start(true)}>Nuevo intento</button></>}
 </section><section style={{marginTop:24}}><h2>Leaderboard</h2><button disabled={busy} onClick={()=>void loadRank(quiz.id)}>Actualizar ranking</button>{rankError&&<p role="alert">{rankError}</p>}
 {!page?.entries.length?<p>Sin resultados todavía.</p>:<ol>{page.entries.map(e=><li key={e.player}>{e.player} — {e.correct}/{e.total} · {(e.durationMs/1000).toFixed(1)} s</li>)}</ol>}
 {page?.nextCursor&&<button onClick={()=>void loadRank(quiz.id,page.nextCursor!)}>Siguiente página</button>}</section><section style={{marginTop:24}}><h2>Mis intentos</h2><button onClick={()=>void loadHistory()}>Consultar historial</button>{historyError&&<p role="alert">{historyError}</p>}{history&&<ul>{history.items.map(a=><li key={a.id}>{a.status} — {a.correct??"-"}/{a.total??"-"} · {new Date(a.startedAt).toLocaleString()}</li>)}</ul>}{history?.nextCursor&&<button onClick={()=>void loadHistory(history.nextCursor!)}>Siguiente página de historial</button>}</section></>}
 <footer>React · Spring Boot · DynamoDB · AWS Lambda · Terraform</footer></main>;
}
const root=createRoot(document.getElementById('root')!);
root.render(<main><p>Inicializando autenticación…</p></main>);
void initAuth().then(auth=>{
 currentUser=auth.user;
 if(!auth.user){root.render(<main><h1>Quiz Arena</h1><p>Inicia sesión para jugar.</p><button onClick={()=>void auth.manager.signinRedirect().catch(e=>root.render(<main role="alert">{String(e)}</main>))}>Iniciar sesión</button></main>);return}
 auth.manager.events.addAccessTokenExpired(()=>{root.render(<main><h1>Sesión vencida</h1><button onClick={()=>void auth.manager.signinRedirect()}>Iniciar sesión</button></main>)});
 root.render(<App logout={auth.logout}/>);
}).catch(e=>root.render(<main><h1>Quiz Arena</h1><p role="alert">{String(e)}</p><button onClick={()=>window.location.assign('/')}>Reintentar</button></main>));
