<#import "template.ftl" as layout>
<@layout.registrationLayout
    displayMessage=!messagesPerField.existsError('username','password')
    displayInfo=realm.password && realm.registrationAllowed && !registrationDisabled??; section>

    <#if section == "header">
        <h2>${msg("loginAccountTitle")}</h2>
        <p>${msg("loginSubtitle")}</p>

    <#elseif section == "form">
        <#if realm.password>
            <form id="kc-form-login" class="pos-form" onsubmit="login.disabled = true; return true;" action="${url.loginAction}" method="post">
                <#if !usernameHidden??>
                    <div class="pos-field">
                        <label for="username">
                            <#if !realm.loginWithEmailAllowed>
                                ${msg("username")}
                            <#elseif !realm.registrationEmailAsUsername>
                                ${msg("usernameOrEmail")}
                            <#else>
                                ${msg("email")}
                            </#if>
                        </label>
                        <input tabindex="1"
                               id="username"
                               name="username"
                               value="${(login.username!'')}"
                               type="text"
                               class="pos-input"
                               placeholder="${msg('posUsernamePlaceholder')}"
                               autofocus
                               autocomplete="username"
                               aria-invalid="<#if messagesPerField.existsError('username','password')>true</#if>"/>
                        <#if messagesPerField.existsError('username','password')>
                            <span id="input-error" class="pos-field-error" aria-live="polite">
                                ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
                            </span>
                        </#if>
                    </div>
                </#if>

                <div class="pos-field">
                    <div class="pos-field-label-row">
                        <label for="password">${msg("password")}</label>
                    </div>
                    <div class="pos-input-wrap">
                        <input tabindex="2"
                               id="password"
                               name="password"
                               type="password"
                               class="pos-input has-toggle"
                               placeholder="${msg('posPasswordPlaceholder')}"
                               autocomplete="current-password"
                               aria-invalid="<#if messagesPerField.existsError('username','password')>true</#if>"/>
                        <button type="button"
                                class="pos-pwd-toggle"
                                data-target="password"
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
                    <#if usernameHidden?? && messagesPerField.existsError('username','password')>
                        <span id="input-error" class="pos-field-error" aria-live="polite">
                            ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
                        </span>
                    </#if>
                </div>

                <#if (realm.rememberMe && !usernameHidden??) || realm.resetPasswordAllowed>
                    <div class="pos-options">
                        <#if realm.rememberMe && !usernameHidden??>
                            <label class="pos-check">
                                <input tabindex="3"
                                       id="rememberMe"
                                       name="rememberMe"
                                       type="checkbox"
                                       <#if login.rememberMe??>checked</#if>>
                                <span>${msg("rememberMe")}</span>
                            </label>
                        <#else>
                            <span></span>
                        </#if>

                        <#if realm.resetPasswordAllowed>
                            <a tabindex="5" href="${url.loginResetCredentialsUrl}">
                                ${msg("doForgotPassword")}
                            </a>
                        </#if>
                    </div>
                </#if>

                <input type="hidden" id="id-hidden-input" name="credentialId"
                       <#if auth.selectedCredential?has_content>value="${auth.selectedCredential}"</#if>/>

                <button tabindex="4" name="login" id="kc-login" type="submit" class="pos-btn pos-btn-primary">
                    ${msg("doLogIn")}
                </button>
            </form>
        </#if>

    <#elseif section == "socialProviders">
        <#if realm.password && social?? && social.providers?has_content>
            <div class="pos-divider">${msg("identity-provider-login-label")}</div>
            <div class="pos-social-list">
                <#list social.providers as p>
                    <a id="social-${p.alias}" class="pos-btn" href="${p.loginUrl}">
                        <span>${p.displayName!}</span>
                    </a>
                </#list>
            </div>
        </#if>

    <#elseif section == "info">
        <#if realm.password && realm.registrationAllowed && !registrationDisabled??>
            <span>${msg("noAccount")} <a tabindex="6" href="${url.registrationUrl}">${msg("doRegister")}</a></span>
        </#if>
    </#if>

</@layout.registrationLayout>
