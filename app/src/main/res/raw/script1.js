(function() {
  'use strict';

  function scrollActiveMenuIntoView() {
    const active = document.getElementsByClassName("menu_a");
    for (let i = 0; i < active.length; i++) {
      active[i].scrollIntoView(false);
    }
  }

  scrollActiveMenuIntoView();

  const loginInput = document.querySelector("#flogin #login");
  if (loginInput) {
    loginInput.placeholder = "Login";
  }
  const passwordInput = document.querySelector("#flogin #heslo");
  if (passwordInput) {
    passwordInput.placeholder = "Password";
  }
})();
