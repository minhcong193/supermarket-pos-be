<#import "template.ftl" as layout>
<@layout.registrationLayout
    displayMessage=!messagesPerField.existsError('password','password-confirm'); section>

    <#if section == "header">
        <h2>${msg("updatePasswordTitle")}</h2>
        <p>${msg("updatePasswordSubtitle")}</p>

    <#elseif section == "form">
        <form id="kc-passwd-update-form" class="pos-form" action="${url.loginAction}" method="post">
            <div class="pos-field">
                <label for="password-new">${msg("passwordNew")}</label>
                <div class="pos-input-wrap">
                    <input type="password"
                           id="password-new"
                           name="password-new"
                           class="pos-input has-toggle"
                           placeholder="${msg('posPasswordPlaceholder')}"
                           autofocus
                           autocomplete="new-password"
                           aria-invalid="<#if messagesPerField.existsError('password','password-confirm')>true</#if>"/>
                    <button type="button"
                            class="pos-pwd-toggle"
                            data-target="password-new"
                            data-show-label="${msg('showPassword')}"
                            data-hide-label="${msg('hidePassword')}"
                            aria-label="${msg('showPassword')}"
                            aria-pressed="false">
                        <svg class="ic-eye" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/>
                            <circle cx="12" cy="12" r="3"/>
                        </svg>
                        <svg class="ic-eye-off" style="display:none" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M17.9 17.9A10.6 10.6 0 0 1 12 19c-6.5 0-10-7-10-7a18.8 18.8 0 0 1 5.1-5.9"/>
                            <path d="M9.9 5.2A10.2 10.2 0 0 1 12 5c6.5 0 10 7 10 7a18.8 18.8 0 0 1-2.5 3.6"/>
                            <path d="M14.1 14.1a3 3 0 1 1-4.2-4.2"/>
                            <path d="M3 3l18 18"/>
                        </svg>
                    </button>
                </div>
                <#if messagesPerField.existsError('password')>
                    <span id="input-error-password" class="pos-field-error" aria-live="polite">
                        ${kcSanitize(messagesPerField.get('password'))?no_esc}
                    </span>
                </#if>
            </div>

            <div class="pos-field">
                <label for="password-confirm">${msg("passwordConfirm")}</label>
                <div class="pos-input-wrap">
                    <input type="password"
                           id="password-confirm"
                           name="password-confirm"
                           class="pos-input has-toggle"
                           placeholder="${msg('posPasswordPlaceholder')}"
                           autocomplete="new-password"
                           aria-invalid="<#if messagesPerField.existsError('password-confirm')>true</#if>"/>
                    <button type="button"
                            class="pos-pwd-toggle"
                            data-target="password-confirm"
                            data-show-label="${msg('showPassword')}"
                            data-hide-label="${msg('hidePassword')}"
                            aria-label="${msg('showPassword')}"
                            aria-pressed="false">
                        <svg class="ic-eye" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/>
                            <circle cx="12" cy="12" r="3"/>
                        </svg>
                        <svg class="ic-eye-off" style="display:none" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M17.9 17.9A10.6 10.6 0 0 1 12 19c-6.5 0-10-7-10-7a18.8 18.8 0 0 1 5.1-5.9"/>
                            <path d="M9.9 5.2A10.2 10.2 0 0 1 12 5c6.5 0 10 7 10 7a18.8 18.8 0 0 1-2.5 3.6"/>
                            <path d="M14.1 14.1a3 3 0 1 1-4.2-4.2"/>
                            <path d="M3 3l18 18"/>
                        </svg>
                    </button>
                </div>
                <#if messagesPerField.existsError('password-confirm')>
                    <span id="input-error-password-confirm" class="pos-field-error" aria-live="polite">
                        ${kcSanitize(messagesPerField.get('password-confirm'))?no_esc}
                    </span>
                </#if>
            </div>

            <div class="pos-options">
                <label class="pos-check">
                    <input type="checkbox" id="logout-sessions" name="logout-sessions" value="on" checked>
                    <span>${msg("logoutOtherSessions")}</span>
                </label>
            </div>

            <#if isAppInitiatedAction??>
                <div class="pos-btn-row">
                    <button type="submit" name="cancel-aia" value="true" class="pos-btn">
                        ${msg("doCancel")}
                    </button>
                    <button type="submit" class="pos-btn pos-btn-primary">
                        ${msg("doSubmit")}
                    </button>
                </div>
            <#else>
                <button type="submit" class="pos-btn pos-btn-primary">
                    ${msg("doSubmit")}
                </button>
            </#if>
        </form>
    </#if>

</@layout.registrationLayout>
