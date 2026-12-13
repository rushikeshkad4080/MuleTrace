// This drawing is only an illustration. Both public pages can draw it without reading any account data.
const strands = document.getElementById('strands');
for (let i = -30; i <= 30; i++) {
    const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
    const y = 240 + 4 * i;
    const end = 240 + i * 16 / 3;
    // Vary the curve gradually so the lines fan out and meet at the same point in the middle.
    const bend = Math.sin(i * Math.PI / 30) * 120;
    path.setAttribute('d', 'M20 ' + y + ' H125 C230 ' + y + ' 202 ' + (240 + bend) +
        ' 320 240 S410 ' + end + ' 520 ' + end + ' H620');
    strands.append(path);
}

// The sign-in page has a form. The landing page uses the other branch for the animation and navigation.
const form = document.querySelector('form');
if (form) {
    const email = form.elements.email;
    const code = form.elements.code;
    const notice = document.getElementById('notice');
    const instructions = document.getElementById('instructions');
    const introduction = instructions.textContent;
    const submit = document.getElementById('submit-login');
    const resend = document.getElementById('resend');
    const change = document.getElementById('change-email');
    let busy = false;
    let retryAt = 0;
    let timer;

    function updateResend() {
        const seconds = Math.ceil((retryAt - Date.now()) / 1000);
        resend.disabled = busy || seconds > 0;
        resend.textContent = seconds > 0 ? 'Resend in ' + seconds + 's' : 'Resend code';
        if (seconds <= 0) clearInterval(timer);
    }

    function showVerification(show) {
        email.readOnly = show;
        code.disabled = !show;
        code.value = '';
        document.getElementById('verification').hidden = !show;
        document.getElementById('code-actions').hidden = !show;
        document.getElementById('submit-label').textContent = show ? 'Verify and sign in' : 'Send code';
        instructions.textContent = show
            ? 'Check your inbox and spam folder. Enter the latest code here within 5 minutes.'
            : introduction;
        if (show) {
            retryAt = Date.now() + 60000;
            clearInterval(timer);
            timer = setInterval(updateResend, 1000);
            code.focus();
        } else {
            clearInterval(timer);
            email.select();
        }
    }

    async function send(verify) {
        if (busy) return;
        busy = true;
        submit.disabled = change.disabled = resend.disabled = true;
        email.readOnly = true;
        notice.textContent = '';
        try {
            const body = new URLSearchParams({email:email.value.trim(), _csrf:form.elements._csrf.value});
            if (verify) body.set('code', code.value);
            const response = await fetch(verify ? '/login' : '/auth/code', {method:'POST', body});
            if (!verify && response.status === 422) {
                showVerification(false);
                notice.textContent = 'Unauthorized email address';
                email.focus();
            } else if (!verify && response.status === 502) {
                showVerification(false);
                notice.textContent = 'We could not send the code. Wait one minute and retry. If this continues, contact the workspace administrator.';
            } else if (!verify && response.status === 429) {
                notice.textContent = 'Too many requests. Wait a minute before retrying. Limit: six codes per hour.';
            } else if (response.status === 403) {
                notice.textContent = 'This page has expired. Reload it to sign in.';
            } else if (verify && response.status === 204) {
                location.replace('/workspace.html');
                return;
            } else if (verify && response.status === 401) {
                notice.textContent = 'Invalid or expired code. Check the latest email or request a new code.';
                code.select();
            } else if (!verify && response.status === 202) {
                showVerification(true);
            } else {
                notice.textContent = 'Email sign-in is unavailable. Contact the workspace administrator.';
            }
        } catch {
            notice.textContent = 'Could not connect. Please try again.';
        } finally {
            email.readOnly = !code.disabled;
            busy = submit.disabled = change.disabled = false;
            updateResend();
        }
    }

    form.onsubmit = event => {
        event.preventDefault();
        send(!code.disabled);
    };
    resend.onclick = () => send(false);
    change.onclick = () => {
        notice.textContent = '';
        showVerification(false);
    };
    // The form must have a session token before either of its POST requests.
    fetch('/csrf').then(r => r.json()).then(({token}) => {
        if (!token) throw new Error();
        form.elements._csrf.value = token;
        submit.disabled = false;
    }).catch(() => notice.textContent = 'Unable to connect. Reload this page to try again.');
} else {
    const motion = document.querySelector('.motion');
    motion.onclick = () => {
        const paused = document.querySelector('figure').classList.toggle('paused');
        motion.textContent = paused ? 'Resume motion' : 'Pause motion';
    };
    const sections = document.querySelectorAll('section[id]');
    const links = document.querySelectorAll('nav a');
    // Let the browser tell us when a section comes into view instead of checking positions on every scroll.
    const observer = new IntersectionObserver(entries => {
        for (const entry of entries) {
            const link = [...links].find(a => a.hash === '#' + entry.target.id);
            if (entry.isIntersecting) link.setAttribute('aria-current', 'location');
            else link.removeAttribute('aria-current');
        }
    }, {rootMargin: '-15% 0px -45%'});
    sections.forEach(section => observer.observe(section));
}
