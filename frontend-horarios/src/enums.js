import { createContext, useContext } from 'react';

export const EnumsContext = createContext(null);

// Catálogos que da el backend en /api/metadata/enums: cada uno es una lista de {valor, etiqueta}.
export function useEnums() {
  const catalogos = useContext(EnumsContext) ?? {};
  return {
    opciones: nombre => catalogos[nombre] ?? [],
    etiqueta: (nombre, valor) => catalogos[nombre]?.find(opcion => opcion.valor === valor)?.etiqueta ?? valor,
  };
}
