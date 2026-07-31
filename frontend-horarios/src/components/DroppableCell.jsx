import React from 'react';
import { useDroppable } from '@dnd-kit/core';

export default function DroppableCell({ id, onClick }) {
  const { isOver, setNodeRef } = useDroppable({
    id: id,
  });

  return (
    <div 
      ref={setNodeRef} 
      onClick={onClick}
      className={`h-20 border-b border-slate-100 dark:border-slate-800 transition-colors ${isOver ? 'bg-teal-50 dark:bg-teal-900/20' : 'hover:bg-slate-50/50 dark:hover:bg-slate-800/50'} relative cursor-pointer group`}
    >
      <div className={`absolute inset-0 border-2 pointer-events-none transition-colors ${isOver ? 'border-teal-400 dark:border-teal-500' : 'border-transparent group-hover:border-slate-200 dark:group-hover:border-slate-700'}`}>
        <div className="absolute inset-0 flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity">
          <span className="text-xl font-light text-slate-300 dark:text-slate-600">+</span>
        </div>
      </div>
    </div>
  );
}
