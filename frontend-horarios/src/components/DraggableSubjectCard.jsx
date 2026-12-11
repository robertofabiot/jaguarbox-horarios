import { useDraggable } from '@dnd-kit/core';
import { GripVertical } from 'lucide-react';
import { useEnums } from '../enums';

export default function DraggableSubjectCard({ materia, onEdit, canDrag }) {
  const { etiqueta } = useEnums();
  const { attributes, listeners, setNodeRef } = useDraggable({ id: materia.id, disabled: !canDrag });

  return (
    <div ref={setNodeRef} className="flex items-start gap-2 rounded-xl bg-[#e8f6f7] p-3 hover:bg-[#d5eef0]">
      {canDrag && (
        <button type="button" {...attributes} {...listeners} aria-label={`Arrastrar ${materia.nombre}`}
          className="mt-1 touch-none cursor-grab text-gray-500 active:cursor-grabbing">
          <GripVertical size={13} />
        </button>
      )}
      <button type="button" onClick={onEdit} className="min-w-0 flex-1 text-left">
        <p className="font-mono text-[10px] tracking-wide text-gray-500">{materia.codigo}</p>
        <p className="text-xs font-semibold leading-snug">{materia.nombre}</p>
      </button>
      <div className="flex shrink-0 flex-col items-end gap-1">
        <span className="rounded-full bg-[#009ca9]/10 px-2 py-0.5 text-[9px] font-semibold text-[#007b85]">{etiqueta('modalidades', materia.modalidadTentativa)}</span>
        {materia.esIntocable && <span className="rounded bg-[#1a2b33] px-1.5 py-0.5 text-[8px] font-bold text-white">FIJO</span>}
      </div>
    </div>
  );
}
