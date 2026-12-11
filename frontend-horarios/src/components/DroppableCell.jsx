import { useDroppable } from '@dnd-kit/core';
import { HOUR_HEIGHT } from '../schedule';

export default function DroppableCell({ id, onClick, disabled }) {
  const { isOver, setNodeRef } = useDroppable({ id, disabled });

  return (
    <button
      type="button"
      ref={setNodeRef}
      onClick={onClick}
      disabled={disabled}
      aria-label={`Añadir clase ${id.replace('-', ' ')}`}
      style={{ height: HOUR_HEIGHT }}
      className={`group block w-full border-b border-gray-100 transition-colors enabled:hover:bg-[#e8f6f7] ${isOver ? 'bg-[#d5eef0] ring-1 ring-inset ring-[#009ca9]' : ''}`}
    >
      <span className={`text-xl text-[#009ca9] opacity-0 ${disabled ? '' : 'group-hover:opacity-100'}`} aria-hidden="true">+</span>
    </button>
  );
}
