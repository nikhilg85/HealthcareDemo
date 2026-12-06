import { useState, useEffect, useCallback } from 'react'
const api = async (path, method = 'GET', body) => {
  const t = localStorage.getItem('tk')
  const r = await fetch('/api' + path, { method, headers: { 'Content-Type': 'application/json', ...(t ? { Authorization: 'Bearer ' + t } : {}) }, body: body && JSON.stringify(body) })
  const d = r.status === 204 || r.headers.get('content-length') === '0' ? null : await r.json().catch(() => null)
  if (!r.ok) throw new Error(d?.error || d?.message || 'Request failed (' + r.status + ')'); return d }
const CATS = ['Clinical Case', 'Medical Research', 'Nursing & Allied', 'Hospital News', 'Career & Licensing']
const F = (s, set) => k => ({ value: s[k] || '', onChange: e => set({ ...s, [k]: e.target.value }) })

export default function App() {
  const [user, setUser] = useState(null), [tab, setTab] = useState('jobs'), [toast, setToast] = useState('')
  const say = m => { setToast(m); setTimeout(() => setToast(''), 2600) }
  useEffect(() => { if (localStorage.getItem('tk')) api('/me').then(setUser).catch(() => localStorage.removeItem('tk')) }, [])
  const out = () => { localStorage.removeItem('tk'); setUser(null); setTab('jobs') }
  const T = ({ id, children }) => <button className={tab === id ? 'on' : ''} onClick={() => setTab(id)}>{children}</button>
  return <>
    <header><b>MedAxis</b><T id="jobs">Jobs</T><T id="community">Community</T>
      {user && <T id="profile">Profile {user.role === 'CANDIDATE' ? user.completion + '%' : ''}</T>}
      {user?.role === 'CANDIDATE' && <T id="apps">My applications</T>}{user?.role === 'EMPLOYER' && <T id="hub">Hiring hub</T>}
      {user ? <button onClick={out}>Sign out</button> : <T id="auth">Sign in</T>}</header>
    <main>
      {tab === 'auth' && <AuthForm say={say} done={u => { setUser(u); setTab('jobs') }} />}
      {tab === 'jobs' && <Jobs user={user} say={say} login={() => setTab('auth')} />}
      {tab === 'community' && <Community user={user} say={say} login={() => setTab('auth')} />}
      {tab === 'profile' && user && <Profile user={user} setUser={setUser} say={say} />}
      {tab === 'apps' && user && <MyApps />}
      {tab === 'hub' && user && <Hub say={say} />}
    </main>{toast && <div className="toast">{toast}</div>}</>
}

function AuthForm({ done, say }) {
  const [s, set] = useState({ role: 'CANDIDATE' }), [reg, setReg] = useState(false), f = F(s, set)
  const go = async () => { try { const d = await api(reg ? '/auth/register' : '/auth/login', 'POST', s); localStorage.setItem('tk', d.token); done(d.user) } catch (e) { say(e.message) } }
  return <div className="card"><h3>{reg ? 'Create your account' : 'Sign in'}</h3>
    {reg && <><input placeholder="Full name or hospital name" {...f('name')} />
      <select {...f('role')}><option value="CANDIDATE">Doctor / nurse / allied professional</option><option value="EMPLOYER">Hospital / clinic</option></select></>}
    <input placeholder="Email" {...f('email')} /><input type="password" placeholder="Password" {...f('password')} />
    <div className="row"><button className="p" onClick={go}>{reg ? 'Create account' : 'Sign in'}</button>
      <button className="g" onClick={() => setReg(!reg)}>{reg ? 'I have an account' : 'New here? Register'}</button></div></div>
}

function Jobs({ user, say, login }) {
  const [q, setQ] = useState(''), [list, setList] = useState([])
  const load = useCallback(() => api('/jobs?q=' + encodeURIComponent(q)).then(setList), [q]); useEffect(() => { load() }, [load])
  const apply = async id => { if (!user) return login(); try { await api(`/jobs/${id}/apply`, 'POST', {}); say('Application sent') } catch (e) { say(e.message) } }
  return <><input placeholder="Search role, specialty, city or hospital" value={q} onChange={e => setQ(e.target.value)} />
    {list.length === 0 && <div className="card m">No jobs match yet. Employers can post openings from the Hiring hub.</div>}
    {list.map(({ job: j, match }) => <div className="card" key={j.id}><div className="row"><b>{j.title}</b>{match && <span className="badge">{match}% match</span>}</div>
      <div className="m">{j.employerName} · {j.specialty} · {j.location} · {j.salary}</div><p>{j.description}</p><div className="m">Skills: {j.skills}</div>
      {user?.role !== 'EMPLOYER' && <button className="p" onClick={() => apply(j.id)}>Apply directly</button>}</div>)}</>
}

function Community({ user, say, login }) {
  const [feed, setFeed] = useState([]), [cat, setCat] = useState(''), [p, setP] = useState({ category: CATS[0] }), f = F(p, setP)
  const load = useCallback(() => api('/posts?category=' + encodeURIComponent(cat)).then(setFeed), [cat]); useEffect(() => { load() }, [load])
  const guard = fn => async (...a) => { if (!user) return login(); try { await fn(...a); load() } catch (e) { say(e.message) } }
  const post = guard(async () => { await api('/posts', 'POST', p); setP({ category: p.category }) })
  const like = guard(id => api(`/posts/${id}/like`, 'POST')), del = guard(id => api(`/posts/${id}`, 'DELETE'))
  const cmt = guard(id => { const text = prompt('Your comment'); return text && api(`/posts/${id}/comments`, 'POST', { text }) })
  return <><div className="row">{['', ...CATS].map(c => <button key={c} className={'g' + (c === cat ? ' on' : '')} onClick={() => setCat(c)}>{c || 'All'}</button>)}</div>
    <div className="card"><select {...f('category')}>{CATS.map(c => <option key={c}>{c}</option>)}</select>
      <input placeholder="Title" {...f('title')} /><textarea rows="3" placeholder="Share a case, protocol or update. Remove patient identifiers." {...f('content')} />
      <input placeholder="Tags: icu, stemi, nursing" {...f('tags')} /><button className="p" onClick={post}>Publish</button></div>
    {feed.map(({ post: x, likes, liked, comments }) => <div className="card" key={x.id}>
      <div className="row"><b>{x.authorName}</b><span className="m">{x.authorHeadline}</span><span className="badge">{x.category}</span></div>
      <h4>{x.title}</h4><p>{x.content}</p><div className="m">{x.tags && x.tags.split(',').map(t => '#' + t.trim()).join(' ')}</div>
      {comments.map(c => <div key={c.id} className="m"><b>{c.authorName}:</b> {c.text}</div>)}
      <div className="row"><button className="g" onClick={() => like(x.id)}>{liked ? 'Endorsed' : 'Endorse'} ({likes})</button>
        <button className="g" onClick={() => cmt(x.id)}>Discuss ({comments.length})</button>
        {user?.id === x.authorId && <button className="g" onClick={() => del(x.id)}>Delete</button>}</div></div>)}</>
}

function Profile({ user, setUser, say }) {
  const [s, set] = useState(user), f = F(s, set)
  const save = async () => { try { setUser(await api('/me', 'PUT', s)); say('Profile saved') } catch (e) { say(e.message) } }
  return <div className="card"><h3>{user.name}</h3>
    {user.role === 'CANDIDATE' && <><div className="bar"><i style={{ width: user.completion + '%' }} /></div><p className="m">Profile {user.completion}% complete. Add headline, specialty, license, 3+ skills and a summary of 30+ characters.</p></>}
    <input placeholder="Headline, e.g. Interventional Cardiologist" {...f('headline')} /><input placeholder="Specialty" {...f('specialization')} />
    <input placeholder="Medical council license number" {...f('license')} /><input placeholder="Skills, comma separated" {...f('skills')} />
    <textarea rows="4" placeholder="Professional summary" {...f('summary')} /><button className="p" onClick={save}>Save profile</button></div>
}

function MyApps() {
  const [l, setL] = useState([]); useEffect(() => { api('/applications/mine').then(setL) }, [])
  return <>{l.length === 0 && <div className="card m">You haven't applied yet. Find a role under Jobs.</div>}
    {l.map(({ application: a, job: j }) => <div className="card row" key={a.id}><b>{j.title}</b><span className="m">{j.employerName}</span><span className="badge">{a.status}</span></div>)}</>
}

function Hub({ say }) {
  const [jobs, setJobs] = useState([]), [open, setOpen] = useState(null), [apps, setApps] = useState([]), [j, setJ] = useState({}), f = F(j, setJ)
  const load = () => api('/jobs/mine').then(setJobs); useEffect(() => { load() }, [])
  const show = async id => { setOpen(id); setApps(await api(`/jobs/${id}/applications`)) }
  const add = async () => { try { await api('/jobs', 'POST', j); setJ({}); load(); say('Job published') } catch (e) { say(e.message) } }
  const mv = async (a, status) => { await api(`/applications/${a}/status`, 'PATCH', { status }); show(open) }
  return <><div className="card"><h3>Post a clinical opening</h3>
    <input placeholder="Job title" {...f('title')} /><input placeholder="Specialty" {...f('specialty')} /><input placeholder="Location" {...f('location')} />
    <input placeholder="Salary range" {...f('salary')} /><input placeholder="Required skills, comma separated" {...f('skills')} /><textarea rows="3" placeholder="Description" {...f('description')} />
    <button className="p" onClick={add}>Publish job</button></div>
    {jobs.map(x => <div className="card" key={x.id}><div className="row"><b>{x.title}</b><button className="g" onClick={() => show(x.id)}>View applicants</button></div>
      {open === x.id && (apps.length === 0 ? <p className="m">No applicants yet.</p> : apps.map(({ application: a, candidate: c }) => <div key={a.id} className="row">
        <span><b>{c.name}</b> <span className="m">{c.headline} · {c.skills}</span></span><span className="badge">{a.status}</span>
        {['SHORTLISTED', 'INTERVIEW', 'HIRED', 'REJECTED'].map(s => <button key={s} className="g" onClick={() => mv(a.id, s)}>{s.toLowerCase()}</button>)}</div>))}</div>)}</>
}
