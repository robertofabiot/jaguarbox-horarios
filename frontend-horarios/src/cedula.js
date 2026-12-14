// La cédula se guarda sin guiones ("0010101900001A"); en pantalla se escribe y se lee con ellos
// ("001-010190-0001A"), que se ponen solos después del tercer y del noveno carácter.
export function cedulaLegible(cedula) {
  const limpia = (cedula ?? '').replace(/[^0-9a-z]/gi, '').toUpperCase().slice(0, 14);
  if (limpia.length <= 3) return limpia;
  if (limpia.length <= 9) return `${limpia.slice(0, 3)}-${limpia.slice(3)}`;
  return `${limpia.slice(0, 3)}-${limpia.slice(3, 9)}-${limpia.slice(9)}`;
}
