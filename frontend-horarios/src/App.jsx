import React, { useState } from 'react';
import TopBar from './components/TopBar';
import Sidebar from './components/Sidebar';
import MainGrid from './components/MainGrid';
import ModalNuevaClase from './components/ModalNuevaClase';
import ModalDocente from './components/ModalDocente';
import ModalMateria from './components/ModalMateria';
import ModalExportacion from './components/ModalExportacion';
import PanelVersiones from './components/PanelVersiones';
import { DndContext, DragOverlay } from '@dnd-kit/core';

// ==============================================================================
// TODO: REMOVE - REEMPLAZAR CON FETCH A /api/clases-programadas
// ==============================================================================

const MOCK_CLASES = [
  {
    id: 'c1',
    materia: { id: 'm1', codigo: 'CB-101', nombre: 'Cálculo I' },
    docente: 'Dr. Juan Pérez',
    grupo: 1,
    modalidad: 'Presencial',
    fija: false,
    sesiones: [{ dia: 'Lunes', horaInicio: '08:00', horaFin: '10:00' }]
  }
];



const MOCK_VERSIONES = [
  { id: 2, numeroVersion: 2, estado: 'BORRADOR', observaciones: 'Ajuste de choques en C-205' },
  { id: 1, numeroVersion: 1, estado: 'EN_REVISION', observaciones: 'Revisión inicial' }
];

function App() {
  const [materias, setMaterias] = useState([]);

  const [clasesProgramadas, setClasesProgramadas] = useState(MOCK_CLASES);
  const [docentes, setDocentes] = useState([]);
  const [versiones, setVersiones] = useState(MOCK_VERSIONES);
  
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [modalData, setModalData] = useState(null); 
  const [claseSeleccionada, setClaseSeleccionada] = useState(null);
  
  const [isModalDocenteOpen, setIsModalDocenteOpen] = useState(false);
  const [docenteSeleccionado, setDocenteSeleccionado] = useState(null);

  const [isModalMateriaOpen, setIsModalMateriaOpen] = useState(false);
  const [materiaSeleccionada, setMateriaSeleccionada] = useState(null);

  const [isPanelVersionesOpen, setIsPanelVersionesOpen] = useState(false);
  const [isModalExportacionOpen, setIsModalExportacionOpen] = useState(false);
  
  const [activeDragId, setActiveDragId] = useState(null);

  const fetchMaterias = async () => {
    try {
      const response = await fetch('http://localhost:8080/api/materias');
      if (response.ok) {
        const data = await response.json();
        setMaterias(data);
      } else {
        console.error("Error al obtener materias", response.status);
      }
    } catch (error) {
      console.error("Error de red al obtener materias:", error);
    }
  };

  const fetchDocentes = async () => {
    try {
      const response = await fetch('http://localhost:8080/api/docentes');
      if (response.ok) {
        const data = await response.json();
        setDocentes(data);
      } else {
        console.error("Error al obtener docentes", response.status);
      }
    } catch (error) {
      console.error("Error de red al obtener docentes:", error);
    }
  };

  React.useEffect(() => {
    fetchMaterias();
    fetchDocentes();
  }, []);

  const currentVersion = versiones[0];

  const handleClonarVersion = () => {
    const highestVersion = Math.max(...(versiones || []).map(v => v.numeroVersion), 0);
    const nuevaVersion = {
      id: Date.now(),
      numeroVersion: highestVersion + 1,
      estado: 'BORRADOR',
      observaciones: `Duplicada desde versión ${highestVersion}`
    };
    setVersiones([nuevaVersion, ...versiones]);
  };

  const handleCambiarEstado = (versionId, nuevoEstado) => {
    setVersiones((versiones || []).map(v => 
      v.id === versionId ? { ...v, estado: nuevoEstado } : v
    ));
  };

  const handleDragStart = (event) => {
    setActiveDragId(event.active.id);
  };

  const handleDragEnd = (event) => {
    setActiveDragId(null);
    const { active, over } = event;

    if (over) {
      // Opened modal with dropped subject and target cell info
      const materiaId = active.id;
      const targetCellId = over.id; // e.g. "Lunes-08:00"
      
      const materia = (materias || []).find(m => m.id === materiaId);
      
      setModalData({
        materia,
        initialCell: targetCellId,
      });
      setIsModalOpen(true);
    }
  };

  const handleCellClick = (day, time) => {
    setModalData({
      materia: null,
      initialCell: `${day}-${time}`
    });
    setClaseSeleccionada(null);
    setIsModalOpen(true);
  };

  const handleClassClick = (clase) => {
    setClaseSeleccionada(clase);
    setIsModalOpen(true);
  };

  return (
    <DndContext onDragStart={handleDragStart} onDragEnd={handleDragEnd}>
      <div className="flex flex-col h-screen bg-white text-slate-900 font-sans selection:bg-teal-200">
        <TopBar 
          currentVersion={currentVersion}
          onOpenVersiones={() => setIsPanelVersionesOpen(true)}
          onExportar={() => setIsModalExportacionOpen(true)}
        />
        <div className="flex flex-1 overflow-hidden">
          <Sidebar 
            materias={materias} 
            docentes={docentes}
            onAddDocente={() => {
              setDocenteSeleccionado(null);
              setIsModalDocenteOpen(true);
            }}
            onEditDocente={(docente) => {
              setDocenteSeleccionado(docente);
              setIsModalDocenteOpen(true);
            }}
            onAddMateria={() => {
              setMateriaSeleccionada(null);
              setIsModalMateriaOpen(true);
            }}
            onEditMateria={(materia) => {
              setMateriaSeleccionada(materia);
              setIsModalMateriaOpen(true);
            }}
          />
          <MainGrid 
            clases={clasesProgramadas} 
            onCellClick={handleCellClick} 
            onClassClick={handleClassClick}
          />
        </div>
        
        <ModalNuevaClase 
          isOpen={isModalOpen} 
          onClose={() => {
            setIsModalOpen(false);
            setModalData(null);
            setClaseSeleccionada(null);
          }} 
          initialData={modalData}
          claseSeleccionada={claseSeleccionada}
          materias={materias}
          onSave={(nuevaClase) => {
            if (claseSeleccionada) {
              console.log(`Editando clase ID: ${claseSeleccionada.id}`);
              setClasesProgramadas((clasesProgramadas || []).map(c => c.id === claseSeleccionada.id ? nuevaClase : c));
            } else {
              setClasesProgramadas([...(clasesProgramadas || []), nuevaClase]);
            }
            setIsModalOpen(false);
            setModalData(null);
            setClaseSeleccionada(null);
          }}
        />

        <ModalDocente 
          isOpen={isModalDocenteOpen}
          onClose={() => setIsModalDocenteOpen(false)}
          initialData={docenteSeleccionado}
          onSave={async (docenteData) => {
            try {
              const url = docenteSeleccionado 
                ? `http://localhost:8080/api/docentes/${docenteSeleccionado.id}`
                : 'http://localhost:8080/api/docentes';
              const method = docenteSeleccionado ? 'PUT' : 'POST';

              const response = await fetch(url, {
                method,
                headers: {
                  'Content-Type': 'application/json'
                },
                body: JSON.stringify(docenteData)
              });

              if (response.ok) {
                await fetchDocentes();
                setIsModalDocenteOpen(false);
              } else {
                console.error("Error al guardar docente", response.status);
              }
            } catch (error) {
              console.error("Error de red al guardar docente:", error);
            }
          }}
        />

        <ModalMateria 
          isOpen={isModalMateriaOpen}
          onClose={() => setIsModalMateriaOpen(false)}
          initialData={materiaSeleccionada}
          onSave={async (materiaData) => {
            try {
              const url = materiaSeleccionada 
                ? `http://localhost:8080/api/materias/${materiaSeleccionada.id}`
                : 'http://localhost:8080/api/materias';
              const method = materiaSeleccionada ? 'PUT' : 'POST';

              const response = await fetch(url, {
                method,
                headers: {
                  'Content-Type': 'application/json'
                },
                body: JSON.stringify(materiaData)
              });

              if (response.ok) {
                await fetchMaterias();
                setIsModalMateriaOpen(false);
              } else {
                console.error("Error al guardar materia", response.status);
              }
            } catch (error) {
              console.error("Error de red al guardar materia:", error);
            }
          }}
        />

        <PanelVersiones 
          isOpen={isPanelVersionesOpen}
          onClose={() => setIsPanelVersionesOpen(false)}
          versiones={versiones}
          onClonarVersion={handleClonarVersion}
          onCambiarEstado={handleCambiarEstado}
        />

        <ModalExportacion 
          isOpen={isModalExportacionOpen}
          onClose={() => setIsModalExportacionOpen(false)}
        />
        
        <DragOverlay dropAnimation={null}>
          {activeDragId ? (
            <div 
              style={{ transformOrigin: '0 0' }}
              className="m-0 p-3.5 bg-white border border-teal-500 rounded-xl shadow-2xl opacity-90 rotate-2 flex items-center w-[288px]"
            >
               <div className="w-1.5 h-10 bg-teal-600 rounded-full mr-3"></div>
               <div>
                  <p className="font-bold text-xs text-slate-400 uppercase tracking-wider mb-0.5">
                    {(materias || []).find(m => m.id === activeDragId)?.codigo}
                  </p>
                  <p className="font-bold text-sm text-slate-800 leading-tight">
                    {(materias || []).find(m => m.id === activeDragId)?.nombre}
                  </p>
               </div>
            </div>
          ) : null}
        </DragOverlay>
      </div>
    </DndContext>
  );
}

export default App;
