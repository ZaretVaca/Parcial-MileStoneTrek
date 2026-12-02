// Demostración de la cadena de hashes en la página de presentación.
// Los valores son los que produce EventoViaje#calcularHash con datos de ejemplo.
(function () {
  var cadena = document.getElementById("cadena");
  var boton = document.getElementById("alterar");
  var estado = document.getElementById("estado-cadena");
  if (!cadena || !boton || !estado) return;
  var texto = estado.querySelector(".lp-status-text");

  boton.addEventListener("click", function () {
    var alterada = cadena.getAttribute("data-state") === "alterada";
    cadena.setAttribute("data-state", alterada ? "intacta" : "alterada");
    boton.setAttribute("aria-pressed", alterada ? "false" : "true");
    boton.textContent = alterada ? "Alterar el peso en origen en la base de datos" : "Restaurar el dato original";
    texto.textContent = alterada
      ? "Cadena íntegra. Semáforo verde."
      : "Evento 2 alterado: el hash guardado no coincide con el recalculado. Semáforo rojo.";
  });
})();
