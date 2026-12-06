// TalentMatch end-to-end smoke test through a real headless Chrome (Chrome DevTools Protocol, no dependency).
// Usage: node e2e.mjs   (backend on :8080 and ng serve on :4200 must be running)
import { spawn, execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync, rmSync } from 'node:fs';
import { join } from 'node:path';
import { tmpdir } from 'node:os';

const APP = 'http://localhost:4200';
const SHOTS = join(tmpdir(), 'tm_shots');
const PROFILE = join(tmpdir(), 'tm_chrome_profile');
const CHROME = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const STAMP = Date.now().toString().slice(-6);
const CANDIDATE = `e2e.candidate.${STAMP}@mail.local`;
const RECRUITER = `e2e.recruiter.${STAMP}@talentmatch.local`;
const JOB_TITLE = `E2E Spring Developer ${STAMP}`;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const results = [];
const problems = [];

rmSync(SHOTS, { recursive: true, force: true });
mkdirSync(SHOTS, { recursive: true });
rmSync(PROFILE, { recursive: true, force: true });

const chrome = spawn(CHROME, ['--headless=new', '--remote-debugging-port=9333', `--user-data-dir=${PROFILE}`,
  '--no-first-run', '--disable-gpu', '--window-size=1366,900', 'about:blank'], { stdio: 'ignore' });

let ws;
let seq = 0;
const pending = new Map();
let currentStep = 'startup';

async function connect() {
  for (let i = 0; i < 40; i++) {
    try {
      const list = await (await fetch('http://127.0.0.1:9333/json/list')).json();
      const page = list.find((t) => t.type === 'page');
      if (page) {
        ws = new WebSocket(page.webSocketDebuggerUrl);
        await new Promise((r) => ws.addEventListener('open', r));
        ws.addEventListener('message', (m) => onMessage(JSON.parse(m.data)));
        return;
      }
    } catch { /* not ready */ }
    await sleep(250);
  }
  throw new Error('Chrome did not start');
}

function onMessage(msg) {
  if (msg.id && pending.has(msg.id)) {
    pending.get(msg.id)(msg);
    pending.delete(msg.id);
    return;
  }
  if (msg.method === 'Runtime.exceptionThrown') {
    problems.push(`[${currentStep}] JS exception: ${msg.params.exceptionDetails.exception?.description ?? msg.params.exceptionDetails.text}`);
  } else if (msg.method === 'Runtime.consoleAPICalled' && msg.params.type === 'error') {
    problems.push(`[${currentStep}] console.error: ${msg.params.args.map((a) => a.value ?? a.description).join(' ')}`);
  } else if (msg.method === 'Network.responseReceived') {
    const { url, status } = msg.params.response;
    if (status >= 400 && url.includes('/api/')) {
      problems.push(`[${currentStep}] HTTP ${status} ${url.replace('http://localhost:8080', '')}`);
    }
  } else if (msg.method === 'Network.loadingFailed' && !msg.params.canceled) {
    problems.push(`[${currentStep}] network failure: ${msg.params.errorText}`);
  }
}

function send(method, params = {}) {
  const id = ++seq;
  ws.send(JSON.stringify({ id, method, params }));
  return new Promise((resolve, reject) => {
    pending.set(id, (m) => (m.error ? reject(new Error(`${method}: ${m.error.message}`)) : resolve(m.result)));
  });
}

const HELPERS = `
  const norm = (s) => (s || '').replace(/\\s+/g, ' ').trim();
  const visible = (el) => !!(el && (el.offsetWidth || el.offsetHeight || el.getClientRects().length));
  const byText = (sel, text) => [...document.querySelectorAll(sel)].filter(visible).find((e) => norm(e.textContent).includes(text));
  const field = (label) => [...document.querySelectorAll('mat-form-field')].filter(visible)
    .find((f) => norm(f.querySelector('mat-label')?.textContent) === label);
`;

async function evaluate(expr) {
  const r = await send('Runtime.evaluate', { expression: `(() => { ${HELPERS} ${expr} })()`, returnByValue: true, awaitPromise: true });
  if (r.exceptionDetails) {
    throw new Error(`evaluate failed: ${r.exceptionDetails.exception?.description ?? r.exceptionDetails.text}`);
  }
  return r.result.value;
}

async function waitFor(expr, what, timeout = 10000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    if (await evaluate(`return !!(${expr});`)) {
      return;
    }
    await sleep(150);
  }
  const text = await evaluate('return norm(document.body.innerText).slice(0, 400);');
  throw new Error(`Timeout waiting for ${what}. Page: ${text}`);
}

const waitText = (text, timeout) => waitFor(`norm(document.body.innerText).includes(${JSON.stringify(text)})`, `text "${text}"`, timeout);

async function goto(path) {
  await send('Page.navigate', { url: APP + path });
  await waitFor(`document.readyState === 'complete' && document.querySelector('app-root')?.children.length`, `load ${path}`);
  await sleep(400);
}

async function click(text, sel = 'button, a') {
  await waitFor(`byText(${JSON.stringify(sel)}, ${JSON.stringify(text)}) && !byText(${JSON.stringify(sel)}, ${JSON.stringify(text)}).disabled`, `clickable "${text}"`);
  await evaluate(`byText(${JSON.stringify(sel)}, ${JSON.stringify(text)}).click();`);
  await sleep(300);
}

async function fill(label, value) {
  await waitFor(`field(${JSON.stringify(label)})`, `field "${label}"`);
  await evaluate(`
    const el = field(${JSON.stringify(label)}).querySelector('input, textarea');
    const proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, ${JSON.stringify(String(value))});
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('blur', { bubbles: true }));`);
}

async function select(label, option) {
  await waitFor(`field(${JSON.stringify(label)})`, `select "${label}"`);
  await evaluate(`field(${JSON.stringify(label)}).querySelector('mat-select').click();`);
  await waitFor(`byText('mat-option', ${JSON.stringify(option)})`, `option "${option}"`);
  await evaluate(`byText('mat-option', ${JSON.stringify(option)}).click();`);
  await sleep(300);
}

async function snack(text) {
  await waitFor(`[...document.querySelectorAll('.mat-mdc-snack-bar-label')].some((s) => norm(s.textContent).includes(${JSON.stringify(text)}))`,
    `snackbar "${text}"`);
}

async function shot(name, width = 1366) {
  await send('Emulation.setDeviceMetricsOverride', { width, height: width < 600 ? 844 : 900, deviceScaleFactor: 1, mobile: width < 600 });
  await sleep(700);
  const { data } = await send('Page.captureScreenshot', { format: 'png' });
  writeFileSync(join(SHOTS, `${name}.png`), Buffer.from(data, 'base64'));
  await send('Emulation.setDeviceMetricsOverride', { width: 1366, height: 900, deviceScaleFactor: 1, mobile: false });
  await sleep(300);
}

async function login(email, password = 'Demo@2026') {
  await goto('/login');
  await evaluate('sessionStorage.clear();');
  await goto('/login');
  await fill('Email', email);
  await fill('Password', password);
  await click('Sign in', 'button');
  await waitFor(`location.pathname === '/dashboard' && document.querySelector('.kpi')`, 'dashboard after login');
}

async function step(name, fn) {
  currentStep = name;
  const before = problems.length;
  try {
    await fn();
    results.push({ name, ok: true, issues: problems.slice(before) });
  } catch (e) {
    results.push({ name, ok: false, error: e.message, issues: problems.slice(before) });
  }
}

function sql(query) {
  return execFileSync('sqlcmd', ['-S', 'localhost', '-E', '-C', '-d', 'TalentMatch', '-W', '-h', '-1', '-Q', `SET NOCOUNT ON; ${query}`],
    { encoding: 'utf8' }).trim();
}

const countRows = (selector) => evaluate(`return document.querySelectorAll(${JSON.stringify(selector)}).length;`);
const pathId = () => evaluate(`return location.pathname.split('/').pop();`);
let jobId;
let acceptedAppId;
let rejectAppId;
let withdrawAppId;

await connect();
for (const domain of ['Page', 'Runtime', 'Network', 'Log']) {
  await send(`${domain}.enable`);
}

// ------------------------------------------------------------------ administrator
await step('Admin: login, global dashboard (indicators + 3 charts)', async () => {
  await login('admin@talentmatch.local');
  if ((await countRows('.kpi')) < 3) throw new Error('less than 3 indicators');
  await waitFor(`document.querySelectorAll('app-chart canvas').length === 3`, '3 charts');
  await shot('admin-dashboard');
  await shot('admin-dashboard-mobile', 390);
});

await step('Admin: user search, creation, deactivation', async () => {
  await goto('/users');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length > 0`, 'user rows');
  await fill('Name or email', 'benali');
  await click('Search', 'button');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 1`, '1 result for benali');
  await fill('Name or email', 'zzzz-nobody');
  await click('Search', 'button');
  await waitText('No account matches your search.');
  await click('New account', 'button');
  await fill('First name', 'Eve');
  await fill('Last name', 'Tester');
  await fill('Email', RECRUITER);
  await fill('Initial password', 'Recruit123');
  await click('Create', 'mat-dialog-actions button');
  await snack('Account created');
  await fill('Name or email', RECRUITER);
  await click('Search', 'button');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 1`, 'new recruiter row');
  await click('Deactivate', 'td button');
  await click('Deactivate', 'mat-dialog-actions button');
  await snack('Account deactivated');
  await waitText('Inactive');
  await shot('admin-users');
});

await step('Admin: audit log shows the user operations', async () => {
  await goto('/audit');
  await waitText(RECRUITER);
  await waitText('User deactivated');
  await shot('admin-audit');
});

await step('Admin: supervision is read-only (no hiring actions, recruiter pages blocked)', async () => {
  await goto('/applications/12');
  await waitText('Status history');
  const forbidden = await evaluate(`return ['Accept', 'Reject', 'Start review', 'Schedule interview', 'Withdraw']
    .filter((t) => byText('button', t));`);
  if (forbidden.length) throw new Error(`hiring actions visible: ${forbidden}`);
  await goto('/jobs/new');
  await waitText('You do not have access to that page.');
  await goto('/jobs');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 10`, '10 offers on first page');
});

await step('Admin: deactivated recruiter cannot log in', async () => {
  await goto('/login');
  await evaluate('sessionStorage.clear();');
  await goto('/login');
  await fill('Email', RECRUITER);
  await fill('Password', 'Recruit123');
  await click('Sign in', 'button');
  await waitText('This account is deactivated');
});

// ------------------------------------------------------------------ recruiter creates and publishes an offer
await step('Recruiter: create a draft offer with validation, then publish', async () => {
  await login('sara.benali@talentmatch.local');
  await shot('recruiter-dashboard');
  await goto('/jobs/new');
  await click('Create draft', 'button');
  await waitText('Title is required');
  await fill('Title', JOB_TITLE);
  await fill('Description', 'Build Spring Boot services. End-to-end test offer.');
  await fill('Department', 'Engineering');
  await fill('Location', 'Rabat');
  await select('Contract type', 'CDI');
  await select('Work mode', 'Hybrid');
  await fill('Minimum salary (MAD / month)', '20000');
  await fill('Maximum salary (MAD / month)', '10000');
  await click('Create draft', 'button');
  await waitText('The minimum salary must not exceed the maximum.');
  await fill('Maximum salary (MAD / month)', '26000');
  await fill('Positions', '1');
  await click('Create draft', 'button');
  await snack('Draft offer created');
  await waitFor(`/^\\/jobs\\/\\d+$/.test(location.pathname)`, 'job detail');
  jobId = await pathId();
  await click('Publish', 'app-page-header button');
  await click('Publish', 'mat-dialog-actions button');
  await snack('Offer published');
  await waitText('Published');
  await shot('recruiter-job-detail');
});

// ------------------------------------------------------------------ candidate registers, applies
await step('Candidate: register, complete profile', async () => {
  await goto('/login');
  await evaluate('sessionStorage.clear();');
  await goto('/register');
  await fill('First name', 'Ezra');
  await fill('Last name', 'Candidate');
  await fill('Email', CANDIDATE);
  await fill('Password', 'short');
  await click('Create account', 'button');
  await waitText('8 to 72 characters, with a letter and a digit');
  await fill('Password', 'Candidate123');
  await click('Create account', 'button');
  await waitText('Welcome to TalentMatch!');
  await fill('Headline', 'Spring and Angular developer');
  await fill('Skills (comma-separated)', 'Java, Spring Boot, Angular');
  await fill('Years of experience', '99');
  await click('Save profile', 'button');
  await waitText('Between 0 and 60');
  await fill('Years of experience', '3');
  await select('Education level', 'Bac+5');
  await click('Save profile', 'button');
  await snack('Profile saved');
  await shot('candidate-profile');
});

await step('Candidate: browse and search offers, apply to 3 offers', async () => {
  await goto('/jobs');
  await fill('Keyword', `${STAMP}`);
  await click('Search', 'button');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 1`, 'search result');
  await shot('candidate-jobs');
  await shot('candidate-jobs-mobile', 390);
  await goto(`/jobs/${jobId}`);
  await fill('Cover letter (optional)', 'I would love to join your team.');
  await click('Submit my application', 'button');
  await snack('Application submitted');
  await waitFor(`/^\\/applications\\/\\d+$/.test(location.pathname)`, 'application page');
  acceptedAppId = await pathId();
  await waitText('Submitted');
  for (const id of [1, 2]) {
    await goto(`/jobs/${id}`);
    await click('Submit my application', 'button');
    await snack('Application submitted');
    await waitFor(`/^\\/applications\\/\\d+$/.test(location.pathname)`, 'application page');
    if (id === 1) rejectAppId = await pathId(); else withdrawAppId = await pathId();
  }
  await goto(`/jobs/${jobId}`);
  await waitText('You have already applied to this offer.');
});

// ------------------------------------------------------------------ recruiter processes the application
await step('Recruiter: notification, review, schedule, complete, accept', async () => {
  await login('sara.benali@talentmatch.local');
  await goto('/notifications');
  await waitText(`Ezra Candidate applied to`);
  await goto('/applications');
  await fill('Keyword', CANDIDATE);
  await click('Search', 'button');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 3`, '3 applications of the e2e candidate');
  await goto(`/applications/${acceptedAppId}`);
  await click('Start review', 'app-page-header button');
  await click('Confirm', 'mat-dialog-actions button');
  await snack('Application is now in review');
  await click('Schedule interview', 'button');
  const d = new Date(Date.now() + 9 * 86400000);
  const local = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}T07:15`;
  await fill('Date and time', local);
  await fill('Location or meeting link', 'https://meet.example/e2e');
  await click('Schedule', 'mat-dialog-actions button');
  await snack('Interview scheduled');
  await waitText('Scheduled');
  await waitFor(`byText('button', 'Complete')?.disabled`, 'complete disabled for a future interview');
  // The interview must have taken place before completion: move it to the past (test-only DB update).
  sql(`UPDATE interviews SET scheduled_at = DATEADD(HOUR, -2, SYSUTCDATETIME()) WHERE application_id = ${acceptedAppId}`);
  await goto(`/applications/${acceptedAppId}`);
  await click('Complete', 'button');
  await click('Mark as completed', 'mat-dialog-actions button');
  await waitText('Rating is required');
  await select('Rating', '4 / 5');
  await fill('Feedback', 'Solid Spring knowledge.');
  await click('Mark as completed', 'mat-dialog-actions button');
  await snack('Interview completed');
  await click('Accept', 'app-page-header button');
  await click('Accept', 'mat-dialog-actions button');
  await snack('Application is now accepted');
  await waitFor(`!byText('app-page-header button', 'Reject')`, 'no more actions');
  await shot('recruiter-application-accepted');
  await shot('recruiter-application-mobile', 390);
});

await step('Recruiter: rejection requires a reason', async () => {
  await goto(`/applications/${rejectAppId}`);
  await click('Reject', 'app-page-header button');
  await click('Reject', 'mat-dialog-actions button');
  await waitText('A comment is required');
  await fill('Reason (required)', 'Position requires more experience.');
  await click('Reject', 'mat-dialog-actions button');
  await snack('Application is now rejected');
});

await step('Recruiter: dashboard reflects the new data', async () => {
  await goto('/dashboard');
  const expected = sql(`SELECT COUNT(*) FROM applications a JOIN job_offers j ON j.id = a.job_offer_id
    WHERE j.recruiter_id = (SELECT id FROM users WHERE email = 'sara.benali@talentmatch.local')`);
  await waitFor(`[...document.querySelectorAll('.kpi')].some((k) => norm(k.innerText).includes('${expected}') && norm(k.innerText).includes('Applications received'))`,
    `received applications = ${expected}`);
});

// ------------------------------------------------------------------ candidate follows up
await step('Candidate: tracks status, no rating visible, notifications, interviews, withdraws', async () => {
  await login(CANDIDATE, 'Candidate123');
  await shot('candidate-dashboard');
  await goto(`/applications/${acceptedAppId}`);
  await waitText('Accepted');
  const leaked = await evaluate(`return norm(document.body.innerText).includes('Solid Spring knowledge') ||
    norm(document.body.innerText).includes('Rating 4/5');`);
  if (leaked) throw new Error('confidential feedback visible to the candidate');
  await goto('/notifications');
  await waitText('is now ACCEPTED');
  await waitFor(`document.querySelector('.mat-badge-content') && norm(document.querySelector('.mat-badge-content').textContent) !== ''`, 'unread badge');
  await click('Mark all as read', 'button');
  await snack('marked as read');
  await waitFor(`!document.querySelector('.mat-badge-content') || document.querySelector('.mat-badge-hidden') || norm(document.querySelector('.mat-badge-content').textContent) === ''`, 'badge cleared');
  await goto('/interviews');
  await click('Past', 'mat-button-toggle button');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 1`, 'one past interview');
  await goto(`/applications/${withdrawAppId}`);
  await click('Withdraw my application', 'button');
  await click('Withdraw', 'mat-dialog-actions button');
  await snack('Application is now withdrawn');
  await goto('/applications');
  await waitFor(`document.querySelectorAll('tr.mat-mdc-row').length === 3`, '3 own applications only');
  await shot('candidate-applications');
  await goto('/users');
  await waitText('You do not have access to that page.');
});

await step('Expired session: invalid token redirects to login', async () => {
  await evaluate(`sessionStorage.setItem('tm.token', 'not-a-valid-token');`);
  await goto('/applications');
  await waitText('Your session has expired');
});

// ------------------------------------------------------------------ report + cleanup
ws.close();
chrome.kill();
const created = { CANDIDATE, RECRUITER, JOB_TITLE, jobId, acceptedAppId, rejectAppId, withdrawAppId };
writeFileSync(join(SHOTS, 'result.json'), JSON.stringify({ created, results, problems }, null, 2));
for (const r of results) {
  console.log(`${r.ok ? 'PASS' : 'FAIL'}  ${r.name}${r.ok ? '' : `\n      ${r.error}`}`);
  for (const i of r.issues) console.log(`      ! ${i}`);
}
console.log(JSON.stringify(created));
process.exit(0);
