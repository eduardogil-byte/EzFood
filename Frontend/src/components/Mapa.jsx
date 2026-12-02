import { useEffect, useRef } from 'react';
import * as L from 'leaflet';
import 'leaflet/dist/leaflet.css';

// Mapa real do OpenStreetMap com Leaflet. Os blocos de imagem exigem internet e a atribuição abaixo.
const TILES = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
const ATRIBUICAO = '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">OpenStreetMap</a>';
const BRASIL = [-14.235, -51.925];

const icone = (tipo) => L.divIcon({
  className: 'ez-pin-icon',
  html: `<span class="map-pin map-pin-${tipo}"></span>`,
  iconSize: [30, 30],
  iconAnchor: [15, 36],
  tooltipAnchor: [0, -34],
});

const valido = (m) => Number.isFinite(m?.latitude) && Number.isFinite(m?.longitude);

/**
 * marcadores: [{ id, latitude, longitude, tipo: 'retirada' | 'entrega', titulo, arrastavel }]
 * trajeto: [[latitude, longitude], ...] desenhado como linha da rota
 */
export default function Mapa({ marcadores = [], trajeto, onClique, onArrastar, className = 'h-64', label = 'Mapa' }) {
  const elemento = useRef(null);
  const mapa = useRef(null);
  const camada = useRef(null);
  const eventos = useRef({});
  eventos.current = { onClique, onArrastar };

  useEffect(() => {
    const m = L.map(elemento.current, { center: BRASIL, zoom: 4, scrollWheelZoom: false });
    L.tileLayer(TILES, { maxZoom: 19, attribution: ATRIBUICAO }).addTo(m);
    camada.current = L.layerGroup().addTo(m);
    m.on('click', (e) => eventos.current.onClique?.(e.latlng.lat, e.latlng.lng));
    mapa.current = m;
    // Dentro de modais o tamanho final só existe depois da animação; recalcula quando mudar.
    const observer = new ResizeObserver(() => m.invalidateSize());
    observer.observe(elemento.current);
    return () => {
      observer.disconnect();
      m.remove();
      mapa.current = null;
    };
  }, []);

  const pontos = marcadores.filter(valido);
  const assinatura = JSON.stringify([pontos.map((p) => [p.id, p.latitude, p.longitude, p.tipo, p.titulo, p.arrastavel]), trajeto || []]);

  useEffect(() => {
    const m = mapa.current;
    if (!m) return;
    camada.current.clearLayers();
    const limites = [];
    if (trajeto?.length > 1) {
      L.polyline(trajeto, { color: '#C2410C', weight: 5, opacity: 0.85, lineCap: 'round' }).addTo(camada.current);
      limites.push(...trajeto);
    }
    pontos.forEach((p) => {
      const marcador = L.marker([p.latitude, p.longitude], {
        icon: icone(p.tipo), draggable: Boolean(p.arrastavel), title: p.titulo || '', keyboard: true,
      });
      if (p.titulo) marcador.bindTooltip(p.titulo, { direction: 'top' });
      if (p.arrastavel) {
        marcador.on('dragend', (e) => {
          const { lat, lng } = e.target.getLatLng();
          eventos.current.onArrastar?.(p.id, lat, lng);
        });
      }
      marcador.addTo(camada.current);
      limites.push([p.latitude, p.longitude]);
    });
    if (limites.length === 1) m.setView(limites[0], Math.max(m.getZoom(), 16));
    else if (limites.length > 1) m.fitBounds(L.latLngBounds(limites), { padding: [40, 40], maxZoom: 16 });
  }, [assinatura]); // eslint-disable-line react-hooks/exhaustive-deps

  return <div className={`map-box ${className}`}>
    <div ref={elemento} className="h-full w-full" role="region" aria-label={label}/>
  </div>;
}
