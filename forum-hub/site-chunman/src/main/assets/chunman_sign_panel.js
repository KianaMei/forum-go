function (action) {
    const styleId = 'chunman-sign-panel-layout'
    const hidden = 'data-chunman-sign-panel-hidden'
    let layout = document.querySelector('style#' + styleId)
    function restore(status) {
        if (layout) {
            layout.remove()
            document.querySelectorAll('[' + hidden + ']').forEach(element => element.removeAttribute(hidden))
        }
        return status
    }
    if (action === 'expand') return restore('expanded')
    if (action !== 'inspect' && action !== 'submit') return 'unsupported'

    const query = new URLSearchParams(location.search)
    query.sort()
    if (!/^https?:$/.test(location.protocol) || !location.pathname.endsWith('/plugin.php') ||
        query.toString() !== 'id=k_misign%3Asign&mobile=2' ||
        document.querySelector('form[id^="loginform"], form[name="login"], form[action*="action=login"], input[type="password"]')) {
        return restore('unsupported')
    }
    const header = document.querySelector('.k_misign_header')
    if (!header && action === 'submit') return 'unsupported'

    const controls = '.cf-turnstile, .g-recaptcha, .h-captcha, .tncode, [data-sitekey], ' +
        'iframe[src*="challenges.cloudflare.com/"], iframe[src*="/recaptcha/"], iframe[src*=".hcaptcha.com/"], ' +
        'iframe[title*="captcha" i], iframe[title*="Cloudflare" i]'
    const protectedArea = controls + ', dialog, [role="dialog"], [role="alertdialog"], [role="alert"], ' +
        '[role="status"], [aria-live], .fwinmask, .comiis_dialog, .tncode_div, .tncode_cover, ' +
        '#challenge-stage, #challenge-message, .captcha-tip, .captcha-message, .verification-prompt'
    function visible(element) {
        const sheet = layout && layout.sheet
        const active = sheet && !sheet.disabled
        if (active) sheet.disabled = true
        try {
            const rect = element.getBoundingClientRect()
            if (!rect.width || !rect.height || element.closest('[hidden], [inert], [aria-hidden="true"]')) return false
            for (let ancestor = element; ancestor; ancestor = ancestor.parentElement) {
                const style = getComputedStyle(ancestor)
                if (style.visibility !== 'visible' || style.opacity === '0') return false
            }
            return true
        } finally {
            if (active) sheet.disabled = false
        }
    }

    function focusPanel() {
        const ancestors = new Set()
        for (const root of document.querySelectorAll(protectedArea)) {
            for (let parent = root.parentElement; parent && parent !== document.documentElement; parent = parent.parentElement) {
                ancestors.add(parent)
            }
        }
        const excluded = new Set()
        for (const parent of ancestors) {
            if (parent.closest(protectedArea)) continue
            for (const child of parent.children) {
                if (ancestors.has(child) || child.matches(protectedArea)) continue
                if (child.matches('script, style, link, meta, label, .tip, .tips, .hint, .error')) continue
                if (!header && child.matches('h1, h2, p, .message, .instructions')) continue
                if (getComputedStyle(child).position === 'fixed' && child.querySelector('iframe')) continue
                excluded.add(child)
            }
        }
        document.querySelectorAll('[' + hidden + ']').forEach(element => {
            if (!excluded.delete(element)) element.removeAttribute(hidden)
        })
        for (const element of excluded) element.setAttribute(hidden, '')
        if (!layout) {
            layout = document.createElement('style')
            layout.id = styleId
            layout.textContent = `
                html, body { margin: 0 !important; padding: 0 !important; }
                [${hidden}] { display: none !important; }
            `
            document.head.appendChild(layout)
        }
        return layout.sheet && !layout.sheet.disabled
    }

    const buttons = []
    const selector = '.k_misign_header ~ a, .k_misign_header a, .k_misign_header + * a'
    for (const link of document.querySelectorAll(selector)) {
        if (link.closest(protectedArea) || link.querySelector(protectedArea + ', iframe')) continue
        const label = link.textContent.replace(/\s+/g, '')
        if (/已签到|已经签到|签到成功/.test(label)) return restore('signed')
        const params = new URLSearchParams(link.search)
        const signLink = link.origin === location.origin && link.pathname === location.pathname &&
            params.getAll('id').join() === 'k_misign:sign' && params.getAll('operation').join() === 'qiandao'
        if (!signLink && !/^(?:立即|马上|我要|点击|去|今日|今天|一键)?签到[!！]?$/.test(label)) continue
        if (link.classList.contains('btn_visited')) return restore('signed')
        const localHandler = link.matches('[href="javascript:;" i], [href="javascript:void(0)" i], [href="javascript:void(0);" i]') ||
            (link.matches('[href="#"]') && link.origin === location.origin && link.pathname === location.pathname) ||
            (!link.hasAttribute('href') && typeof link.onclick === 'function')
        buttons.push(signLink || localHandler ? link : null)
    }

    if (action === 'inspect' && Array.from(document.querySelectorAll(controls)).some(visible)) {
        return focusPanel() ? 'widget' : restore('unsupported')
    }

    if (action === 'inspect') restore()
    const button = buttons.length === 1 && buttons[0]
    const unavailable = action === 'submit' ? 'blocked' : 'unsupported'
    if (!button || button.closest('[disabled], [aria-disabled="true"], .disabled, .btn_disabled, .btn_visited') ||
        button.hasAttribute('download') || (button.target && button.target !== '_self')) return unavailable
    if (!visible(button) || getComputedStyle(button).pointerEvents === 'none') return unavailable
    if (action === 'inspect') return 'ready'
    button.click()
    return 'submitted'
}
