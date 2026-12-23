<#macro registrationLayout bodyClass="" displayInfo=false displayMessage=true displayRequiredFields=false>
<!DOCTYPE html>
<html lang="${(locale.currentLanguageTag)!'vi'}">
<head>
    <meta charset="utf-8">
    <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
    <meta name="robots" content="noindex, nofollow">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <#if properties.meta?has_content>
        <#list properties.meta?split(' ') as meta>
            <meta name="${meta?split('==')[0]}" content="${meta?split('==')[1]}"/>
        </#list>
    </#if>
    <title>${msg("loginTitle",(realm.displayName!''))}</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700&family=IBM+Plex+Mono:wght@400;500&display=swap" rel="stylesheet">
    <#if properties.styles?has_content>
        <#list properties.styles?split(' ') as style>
            <link href="${url.resourcesPath}/${style}" rel="stylesheet"/>
        </#list>
    </#if>
    <#if properties.scripts?has_content>
        <#list properties.scripts?split(' ') as script>
            <script src="${url.resourcesPath}/${script}" type="text/javascript"></script>
        </#list>
    </#if>
    <#if scripts??>
        <#list scripts as script>
            <script src="${script}" type="text/javascript"></script>
        </#list>
    </#if>
</head>
<body class="${bodyClass}">
<div class="pos-auth-shell">
    <!-- Left dark ledger branding panel -->
    <aside class="pos-auth-aside">
        <div class="pos-brand">
            <div class="pos-brand-mark" aria-hidden="true">HX</div>
            <div>
                <div class="pos-brand-name">${msg("posBrandName")}</div>
                <div class="pos-brand-sub">${msg("posBrandTagline")}</div>
            </div>
        </div>
    </aside>

    <!-- Right working canvas with login card -->
    <main class="pos-auth-main">
        <#if realm.internationalizationEnabled && locale?? && locale.supported?size gt 1>
            <nav class="pos-locale-bar" aria-label="Language">
                <#list locale.supported as l>
                    <a href="${l.url}"
                       class="pos-locale-pill<#if l.languageTag == (locale.currentLanguageTag!'')> active</#if>">
                        ${l.label}
                    </a>
                </#list>
            </nav>
        </#if>

        <div class="pos-card">
            <div class="pos-card-header">
                <#nested "header">
            </div>

            <#if auth?has_content && auth.showUsername() && !auth.showResetCredentials()>
                <div class="pos-attempted-user">
                    <span>${auth.attemptedUsername}</span>
                    <a id="reset-login" href="${url.loginRestartFlowUrl}" title="${msg('restartLoginTooltip')}">
                        ${msg("restartLoginTooltip")}
                    </a>
                </div>
            </#if>

            <#if displayMessage && message?has_content && (message.type != 'warning' || !isAppInitiatedAction??)>
                <div class="pos-alert ${message.type}" role="alert">
                    <#if message.type == 'error'>
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <circle cx="12" cy="12" r="9"/>
                            <path d="M12 8v5M12 16.5h.01"/>
                        </svg>
                    <#elseif message.type == 'warning'>
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M10.3 3.9 2.3 18a2 2 0 0 0 1.7 3h16a2 2 0 0 0 1.7-3l-8-14.1a2 2 0 0 0-3.4 0Z"/>
                            <path d="M12 9v4M12 17h.01"/>
                        </svg>
                    <#elseif message.type == 'success'>
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <circle cx="12" cy="12" r="9"/>
                            <path d="m9 12 2 2 4-4"/>
                        </svg>
                    <#else>
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <circle cx="12" cy="12" r="9"/>
                            <path d="M12 11v5M12 8h.01"/>
                        </svg>
                    </#if>
                    <span>${kcSanitize(message.summary)?no_esc}</span>
                </div>
            </#if>

            <#nested "form">

            <#if auth?has_content && auth.showTryAnotherWayLink()>
                <form id="kc-select-try-another-way-form" action="${url.loginAction}" method="post" class="pos-back-link">
                    <input type="hidden" name="tryAnotherWay" value="on"/>
                    <a href="#" id="try-another-way"
                       onclick="document.forms['kc-select-try-another-way-form'].submit();return false;">
                        ${msg("doTryAnotherWay")}
                    </a>
                </form>
            </#if>

            <#nested "socialProviders">

            <#if displayInfo>
                <div class="pos-info-box">
                    <#nested "info">
                </div>
            </#if>
        </div>
    </main>
</div>

<script>
(function () {
    document.querySelectorAll('.pos-pwd-toggle').forEach(function (btn) {
        btn.addEventListener('click', function () {
            var targetId = btn.getAttribute('data-target');
            var input = document.getElementById(targetId);
            if (!input) return;
            var isHidden = input.type === 'password';
            input.type = isHidden ? 'text' : 'password';
            btn.setAttribute('aria-pressed', isHidden ? 'true' : 'false');
            var showLabel = btn.getAttribute('data-show-label') || 'Show password';
            var hideLabel = btn.getAttribute('data-hide-label') || 'Hide password';
            btn.setAttribute('aria-label', isHidden ? hideLabel : showLabel);
            var eyeOpen = btn.querySelector('.ic-eye');
            var eyeOff = btn.querySelector('.ic-eye-off');
            if (eyeOpen && eyeOff) {
                eyeOpen.style.display = isHidden ? 'none' : 'block';
                eyeOff.style.display = isHidden ? 'block' : 'none';
            }
        });
    });
})();
</script>
</body>
</html>
</#macro>
