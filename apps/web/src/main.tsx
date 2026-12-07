import { StrictMode, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './style.css';

type Question = {id: string; text: string; options: string[]};
type Quiz = {id: string; title: string; questions: Question[]};
type Result = {correct: number; total: number};
async function api<T>(path: string, init?: RequestInit): Promise<T> {
  const r = await fetch('/api' + path, init);
  if (!r.ok) throw new Error('Error de API (' + r.status + ')');
  return r.json() as Promise<T>;
}
function App() {
  const [quiz, setQuiz] = useState<Quiz | null>(null);
  const [answers, setAnswers] = useState<Record<string, number>>({});
  const [result, setResult] = useState<Result | null>(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  async function load() {
    setLoading(true); setError('');
    try { const data = await api<Quiz[]>('/sets'); setQuiz(data[0] ?? null); setAnswers({}); setResult(null); }
    catch (e) { setError(e instanceof Error ? e.message : 'No se pudo cargar'); }
    finally { setLoading(false); }
  }
  useEffect(() => { void load(); }, []);
  async function submit() {
    if (!quiz || busy) return;
    setBusy(true); setError('');
    try {
      setResult(await api<Result>('/sets/' + encodeURIComponent(quiz.id) + '/score', {
        method: 'POST', headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({answers})
      }));
    } catch (e) { setError(e instanceof Error ? e.message : 'No se pudo enviar'); }
    finally { setBusy(false); }
  }
  return <main><header><span className="eyebrow">AWS SERVERLESS LAB</span><h1>Quiz Arena</h1><p>Demuestra tus conocimientos de arquitectura cloud.</p></header>
    <p className="notice">Demo técnica · Sin autenticación ni ranking persistente</p>
    {error && <div role="alert">{error} <button onClick={() => void load()}>Reintentar carga</button></div>}
    {loading ? <p role="status">Cargando cuestionario…</p> : !quiz ? <p>No hay quizzes disponibles.</p> :
      <section><h2>{quiz.title}</h2><p>{Object.keys(answers).length} / {quiz.questions.length} respondidas</p>
        {quiz.questions.map(q => <fieldset key={q.id} disabled={busy || result !== null}>
          <legend>{q.text}</legend>
          {q.options.map((option, i) => <label key={i}><input type="radio" name={q.id} checked={answers[q.id] === i} onChange={() => setAnswers(a => ({...a, [q.id]: i}))}/>{option}</label>)}
        </fieldset>)}
        {result ? <div role="status"><h2>Resultado: {result.correct} / {result.total}</h2><button onClick={() => {setAnswers({}); setResult(null);}}>Volver a intentar</button></div> :
          <button disabled={busy || quiz.questions.some(q => answers[q.id] === undefined)} onClick={() => void submit()}>{busy ? 'Enviando…' : 'Calcular puntuación'}</button>}
      </section>}
    <footer>React · Spring Boot · AWS Lambda · Terraform</footer></main>;
}
createRoot(document.getElementById('root')!).render(<StrictMode><App/></StrictMode>);
