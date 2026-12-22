<#import "template.ftl" as layout>
<@layout.registrationLayout
    displayInfo=false
    displayMessage=!messagesPerField.existsError('username'); section>

    <#if section == "header">
        <h2>${msg("emailForgotTitle")}</h2>
        <p>${msg("emailInstruction")}</p>

    <#elseif section == "form">
        <form id="kc-reset-password-form" class="pos-form" action="${url.loginAction}" method="post">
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
                <input type="text"
                       id="username"
                       name="username"
                       class="pos-input"
                       placeholder="${msg('posUsernamePlaceholder')}"
                       autofocus
                       value="${(auth.attemptedUsername!'')}"
                       aria-invalid="<#if messagesPerField.existsError('username')>true</#if>"/>
                <#if messagesPerField.existsError('username')>
                    <span id="input-error-username" class="pos-field-error" aria-live="polite">
                        ${kcSanitize(messagesPerField.get('username'))?no_esc}
                    </span>
                </#if>
            </div>

            <button type="submit" class="pos-btn pos-btn-primary">
                ${msg("doSubmit")}
            </button>

            <div class="pos-back-link">
                <a href="${url.loginUrl}">&larr; ${msg("backToLogin")}</a>
            </div>
        </form>
    </#if>

</@layout.registrationLayout>
