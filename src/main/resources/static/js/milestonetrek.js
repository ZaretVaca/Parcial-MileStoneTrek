// Envía el formulario al cambiar un <select class="auto-submit"> (asignación de rol en Usuarios).
document.addEventListener("change", function (e) {
  if (e.target.matches("select.auto-submit")) {
    e.target.form.submit();
  }
});
