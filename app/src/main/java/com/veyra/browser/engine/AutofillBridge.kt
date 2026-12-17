package com.veyra.browser.engine

import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.veyra.browser.data.model.AutofillProfile
import com.veyra.browser.data.model.SavedCredential
import org.json.JSONObject

class AutofillJsInterface(
    private val onCredentialCaptured: (origin: String, username: String, password: String) -> Unit,
    private val onLoginFormFocused: (origin: String) -> Unit
) {
    @JavascriptInterface
    fun onFormSubmitted(origin: String, username: String, password: String) {
        if (username.isNotBlank() && password.isNotBlank()) {
            onCredentialCaptured(origin, username, password)
        }
    }

    @JavascriptInterface
    fun onPasswordFieldFocused(origin: String) {
        onLoginFormFocused(origin)
    }
}

object AutofillScripts {
    const val HOOK_FORMS_JS = """
        (function() {
            if (window.__veyraAutofillHooked) return;
            window.__veyraAutofillHooked = true;
            var notifyFocus = function() {
                if (window.VeyraAutofill) {
                    window.VeyraAutofill.onPasswordFieldFocused(location.hostname);
                }
            };
            document.addEventListener('focusin', function(e) {
                var t = e.target;
                if (!t || t.tagName !== 'INPUT') return;
                var type = (t.type || '').toLowerCase();
                var ac = (t.autocomplete || '').toLowerCase();
                if (type === 'password' || type === 'email' || ac.indexOf('username') !== -1) {
                    notifyFocus();
                }
            }, true);
            document.addEventListener('submit', function(e) {
                var form = e.target;
                if (!form || !form.querySelector) return;
                var passEl = form.querySelector('input[type="password"]');
                if (!passEl || !passEl.value) return;
                var userEl = form.querySelector('input[type="email"], input[type="text"], input[name*="user"], input[name*="login"], input[autocomplete="username"]');
                var userVal = userEl ? (userEl.value || '') : '';
                if (userVal && passEl.value && window.VeyraAutofill) {
                    window.VeyraAutofill.onFormSubmitted(location.hostname, userVal, passEl.value);
                }
            }, true);
        })();
    """

    fun fillCredential(webView: WebView, credential: SavedCredential) {
        val u = JSONObject.quote(credential.username)
        val p = JSONObject.quote(credential.password)
        val js = """
            (function() {
                var passEl = document.querySelector('input[type="password"]');
                var userEl = document.querySelector('input[type="email"], input[autocomplete="username"], input[name*="user"], input[name*="login"], input[type="text"]');
                function setVal(el, val) {
                    if (!el) return;
                    var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                    setter.call(el, val);
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }
                setVal(userEl, $u);
                setVal(passEl, $p);
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }

    fun fillProfile(webView: WebView, profile: AutofillProfile) {
        val name = JSONObject.quote(profile.fullName)
        val email = JSONObject.quote(profile.email)
        val phone = JSONObject.quote(profile.phone)
        val address = JSONObject.quote(profile.address)
        val js = """
            (function() {
                function setVal(sel, val) {
                    if (!val) return;
                    var el = document.querySelector(sel);
                    if (!el) return;
                    var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                    setter.call(el, val);
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }
                setVal('input[autocomplete="name"], input[name*="name"]', $name);
                setVal('input[type="email"], input[autocomplete="email"], input[name*="email"]', $email);
                setVal('input[type="tel"], input[autocomplete="tel"], input[name*="phone"]', $phone);
                setVal('input[autocomplete="street-address"], input[name*="address"]', $address);
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }
}
