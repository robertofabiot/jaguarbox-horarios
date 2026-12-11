import { useRef, useState } from 'react';

const HEX = /^#[\da-f]{6}$/i;

function toHsl(hex) {
  const [red, green, blue] = hex.slice(1).match(/../g).map(channel => parseInt(channel, 16) / 255);
  const max = Math.max(red, green, blue);
  const min = Math.min(red, green, blue);
  const delta = max - min;
  const lightness = (max + min) / 2;
  if (delta === 0) return [0, 0, Math.round(lightness * 100)];
  const sector = max === red ? (green - blue) / delta : max === green ? 2 + (blue - red) / delta : 4 + (red - green) / delta;
  return [Math.round((sector * 60 + 360) % 360), Math.round(100 * delta / (1 - Math.abs(2 * lightness - 1))), Math.round(lightness * 100)];
}

function toHex([hue, saturation, lightness]) {
  const level = lightness / 100;
  const amplitude = saturation / 100 * Math.min(level, 1 - level);
  const channels = [0, 8, 4].map(offset => {
    const position = (offset + hue / 30) % 12;
    const channel = level - amplitude * Math.max(-1, Math.min(position - 3, 9 - position, 1));
    return Math.round(channel * 255).toString(16).padStart(2, '0');
  });
  return `#${channels.join('')}`;
}

function ColorPanel({ color, onApply, onCancel }) {
  const [hsl, setHsl] = useState(() => toHsl(color));
  const [hex, setHex] = useState(color);
  const [hue, saturation, lightness] = hsl;
  const sliders = [
    ['Tono', 360, 'linear-gradient(to right, red, yellow, lime, cyan, blue, magenta, red)'],
    ['Saturación', 100, `linear-gradient(to right, hsl(${hue} 0% ${lightness}%), hsl(${hue} 100% ${lightness}%))`],
    ['Luminosidad', 100, `linear-gradient(to right, black, hsl(${hue} ${saturation}% 50%), white)`],
  ];

  return (
    <form className="w-64 space-y-3 rounded-xl border border-gray-200 bg-white p-4 text-xs shadow-xl"
      onSubmit={event => { event.preventDefault(); if (HEX.test(hex)) onApply(hex); }}>
      <div aria-label="Vista previa del color" className="h-12 rounded-lg border border-black/10" style={{ backgroundColor: HEX.test(hex) ? hex : toHex(hsl) }} />
      {sliders.map(([label, max, background], index) => (
        <label key={label} className="block font-semibold uppercase tracking-wide text-gray-500">
          {label}
          <input className="teacher-slider mt-1 block w-full" type="range" min="0" max={max} value={hsl[index]} style={{ background }}
            onChange={event => {
              const next = hsl.map((value, channel) => channel === index ? Number(event.target.value) : value);
              setHsl(next);
              setHex(toHex(next));
            }} />
        </label>
      ))}
      <input aria-label="Color hexadecimal" className="w-full rounded-lg border border-gray-200 p-2 font-mono" value={hex} maxLength={7}
        onChange={event => {
          setHex(event.target.value);
          if (HEX.test(event.target.value)) setHsl(toHsl(event.target.value));
        }} />
      <div className="flex gap-2">
        <button type="submit" className="schedule-action schedule-primary flex-1 disabled:opacity-50" disabled={!HEX.test(hex)}>Aplicar</button>
        <button type="button" className="schedule-action flex-1 border border-gray-200" onClick={onCancel}>Cancelar</button>
      </div>
    </form>
  );
}

export default function TeacherColor({ label, color, onChange }) {
  const trigger = useRef(null);
  const [position, setPosition] = useState(null);

  function close() {
    setPosition(null);
    trigger.current.focus();
  }

  return (
    <div onKeyDown={event => { if (event.key === 'Escape' && position) close(); }}>
      <button type="button" ref={trigger} aria-label={label} aria-expanded={Boolean(position)} style={{ backgroundColor: color }}
        className="absolute right-3 top-1/2 h-6 w-6 -translate-y-1/2 rounded-full border-2 border-white shadow-sm hover:scale-110"
        onClick={event => {
          const rect = event.currentTarget.getBoundingClientRect();
          setPosition(current => current ? null : {
            left: Math.max(8, Math.min(rect.right + 8, window.innerWidth - 264)),
            top: Math.max(8, Math.min(rect.top, window.innerHeight - 312)),
          });
        }} />
      {position && (
        <>
          <div className="fixed inset-0 z-30" onClick={close} />
          <div className="fixed z-40 max-h-[95dvh] overflow-auto" style={position}>
            <ColorPanel color={color} onCancel={close} onApply={next => { onChange(next); close(); }} />
          </div>
        </>
      )}
    </div>
  );
}
