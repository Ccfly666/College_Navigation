/* JWT for HTTP, login-created HttpSession retained for existing WebSocket clients. */
(function (window) {
  'use strict';
  var key = 'college.jwt';
  var Auth = window.CollegeAuth = {
    token: function () { return window.localStorage.getItem(key); },
    save: function (data) { if (data && data.token) window.localStorage.setItem(key, data.token); },
    clear: function () { window.localStorage.removeItem(key); },
    logout: function () { return originalFetch('/logout', {method: 'POST', credentials: 'same-origin'}).finally(function () { Auth.clear(); window.location.href = '/CN_Web/HTML/Login.html'; }); }
  };
  function credentialRequest(url) { return /\/(identify|signin)(?:[?#]|$)/.test(url || ''); }
  function sameOrigin(url) { try { return new URL(url, window.location.href).origin === window.location.origin; } catch (e) { return false; } }
  if (window.axios) {
    window.axios.interceptors.request.use(function (config) {
      if (Auth.token() && sameOrigin(config.url) && !credentialRequest(config.url)) config.headers.Authorization = 'Bearer ' + Auth.token();
      return config;
    });
    window.axios.interceptors.response.use(function (response) {
      if (/\/identify$/.test(response.config.url) && response.data.code === 1) Auth.save(response.data.data);
      return response;
    }, function (error) {
      if (error.response && error.response.status === 401) Auth.clear();
      return Promise.reject(error);
    });
  }
  var originalFetch = window.fetch.bind(window);
  window.fetch = function (input, options) {
    var url = typeof input === 'string' ? input : input.url;
    options = Object.assign({}, options);
    if (Auth.token() && sameOrigin(url) && !credentialRequest(url)) {
      var headers = new Headers(options.headers || (input && input.headers));
      headers.set('Authorization', 'Bearer ' + Auth.token()); options.headers = headers;
    }
    return originalFetch(input, options).then(function (response) {
      if (response.status === 401) Auth.clear();
      if (/\/identify$/.test(url)) response.clone().json().then(function (result) { if (result.code === 1) Auth.save(result.data); }).catch(function () {});
      return response;
    });
  };
})(window);
