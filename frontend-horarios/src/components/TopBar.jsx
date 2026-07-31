import React, { useRef, useState, useEffect } from 'react';
import { Download, History, Upload, Bell, Settings } from 'lucide-react';
import ModalConfiguracion from './ModalConfiguracion';

export default function TopBar({ currentVersion, onOpenVersiones, onExportar, carreras, selectedCarreraId, onCarreraChange }) {
  const fileInputRef = useRef(null);
  const [notifications, setNotifications] = useState([]);
  const [showNotifications, setShowNotifications] = useState(false);
  const [showConfig, setShowConfig] = useState(false);

  useEffect(() => {
    fetchNotifications();
  }, []);

  const fetchNotifications = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/notificaciones');
      if (res.ok) {
        setNotifications(await res.json());
      }
    } catch(e) {}
  };

  const unreadCount = notifications.filter(n => !n.leida).length;

  const markAsRead = async (id) => {
    try {
      await fetch(`http://localhost:8080/api/notificaciones/${id}/leer`, { method: 'PUT' });
      setNotifications(notifications.map(n => n.id === id ? {...n, leida: true} : n));
    } catch(e) {}
  };

  const handleImport = async (event) => {
    const file = event.target.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append('archivo', file);

    try {
      const response = await fetch('http://localhost:8080/api/exportaciones/importar-revision', {
        method: 'POST',
        body: formData,
      });

      if (response.ok) {
        alert('Revisión importada exitosamente. Se han actualizado los estados de las clases.');
        // Para recargar los datos, la app principal debe encargarse, pero con window.location.reload() basta por ahora
        // o si prefieres evitar el reload forzado, avísame y pasamos un callback onImportSuccess.
        window.location.reload(); 
      } else {
        alert('Error al importar la revisión.');
      }
    } catch (error) {
      console.error('Error uploading file:', error);
      alert('Error de red al importar.');
    } finally {
      // Limpiar input
      event.target.value = null;
    }
  };
  const formatEstado = (estado) => {
    switch(estado) {
      case 'BORRADOR': return 'Borrador';
      case 'EN_REVISION': return 'En Revisión';
      case 'APROBADA': return 'Aprobada';
      case 'RECHAZADA': return 'Rechazada';
      case 'EXPORTADA': return 'Exportada';
      default: return estado;
    }
  };
  const versionText = currentVersion ? `Versión ${currentVersion.numeroVersion} (${formatEstado(currentVersion.estado)})` : 'Versiones';

  return (
    <header className="h-16 bg-white border-b border-slate-200 flex items-center justify-between px-6 shrink-0 shadow-sm z-20 relative">
      <div className="flex items-center">
        <div className="w-8 h-8 bg-teal-600 rounded-lg flex items-center justify-center mr-3 shadow-sm">
          <span className="text-white font-bold text-lg leading-none tracking-tighter">J</span>
        </div>
        <span className="text-xl font-bold bg-gradient-to-r from-slate-800 to-slate-600 bg-clip-text text-transparent">
          JaguarBox
        </span>
      </div>
      
      <div className="flex-1 max-w-md mx-8">
        <select 
          value={selectedCarreraId || ''}
          onChange={(e) => onCarreraChange(e.target.value)}
          className="w-full bg-slate-50 border border-slate-200 rounded-lg px-4 py-2 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-transparent transition-all shadow-inner"
        >
          {carreras && carreras.map(c => (
             <option key={c.id} value={c.id}>{c.nombre} - {c.semestre} Semestre</option>
          ))}
        </select>
      </div>

      <div className="flex items-center space-x-3">
        {/* Notificaciones */}
        <div className="relative">
          <button onClick={() => setShowNotifications(!showNotifications)} className="p-2 text-slate-500 hover:text-slate-700 hover:bg-slate-100 rounded-full transition-colors relative flex items-center justify-center">
            <Bell className="w-5 h-5" />
            {unreadCount > 0 && (
              <span className="absolute top-1.5 right-1.5 w-2 h-2 bg-red-500 rounded-full shadow-sm ring-2 ring-white"></span>
            )}
          </button>
          
          {showNotifications && (
            <div className="absolute right-0 mt-2 w-80 bg-white rounded-xl shadow-xl border border-slate-200 z-50 overflow-hidden flex flex-col">
              <div className="px-4 py-3 border-b border-slate-100 bg-slate-50/80 flex justify-between items-center backdrop-blur-sm">
                <h3 className="font-bold text-slate-800">Notificaciones</h3>
                {unreadCount > 0 && (
                  <span className="text-[10px] font-bold bg-teal-100 text-teal-800 px-2 py-0.5 rounded-full">{unreadCount} nuevas</span>
                )}
              </div>
              <div className="max-h-[300px] overflow-y-auto">
                {notifications.length === 0 ? (
                  <p className="p-6 text-center text-sm text-slate-500 font-medium">No hay notificaciones</p>
                ) : (
                  notifications.map(n => (
                    <div key={n.id} onClick={() => !n.leida && markAsRead(n.id)} className={`p-4 border-b border-slate-50 text-sm transition-colors ${n.leida ? 'opacity-70 bg-white' : 'bg-blue-50/30 cursor-pointer hover:bg-blue-50/50'}`}>
                      <p className={`text-slate-700 leading-snug ${!n.leida ? 'font-semibold' : 'font-medium'}`}>{n.mensaje}</p>
                      <p className="text-[10px] font-bold text-slate-400 mt-2 uppercase tracking-wide">{new Date(n.fechaCreacion).toLocaleString()}</p>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </div>

        {/* Configuración */}
        <button onClick={() => setShowConfig(true)} className="p-2 text-slate-500 hover:text-slate-700 hover:bg-slate-100 rounded-full transition-colors mr-2">
          <Settings className="w-5 h-5" />
        </button>

        <div className="w-px h-6 bg-slate-200 mx-1"></div>

        <button 
          onClick={onOpenVersiones}
          className="flex items-center px-4 py-2 text-sm font-bold text-slate-600 hover:text-slate-900 hover:bg-slate-100 rounded-lg transition-colors border border-slate-200 shadow-sm"
        >
          <History className="w-4 h-4 mr-2 text-slate-400" />
          {versionText}
        </button>
        
        <input 
          type="file" 
          accept=".xlsx, .xls"
          ref={fileInputRef} 
          onChange={handleImport} 
          className="hidden" 
        />
        
        <button 
          onClick={() => fileInputRef.current.click()}
          className="flex items-center px-4 py-2 text-sm font-medium text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 rounded-lg transition-colors shadow-sm"
          title="Importar Excel con las revisiones de Sala Docente"
        >
          <Upload className="w-4 h-4 mr-2" />
          Importar
        </button>

        <button 
          onClick={onExportar}
          className="flex items-center px-4 py-2 text-sm font-medium text-white bg-teal-600 hover:bg-teal-700 rounded-lg transition-colors shadow-md hover:shadow-lg transform hover:-translate-y-px"
        >
          <Download className="w-4 h-4 mr-2" />
          Exportar
        </button>
      </div>

      {showConfig && <ModalConfiguracion onClose={() => setShowConfig(false)} />}
    </header>
  );
}
