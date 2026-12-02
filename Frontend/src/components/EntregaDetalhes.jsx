import { useEffect, useState } from 'react';
import { Clock3, ExternalLink, Package, UserRound } from 'lucide-react';
import { dateTime } from '../lib/format';
import { linksNavegacao, temCoordenadas } from '../lib/geo';
import { api } from '../lib/api';
import { Button, LoadingState, Modal, StatusBadge } from './UI';
import { DeadlineInfo, DeliveryRoute, RouteSummary } from './EntregaCard';
import Mapa from './Mapa';

const STEPS = ['DISPONIVEL', 'ACEITA', 'RETIRADA', 'EM_ROTA', 'ENTREGUE'];

function MapaDaEntrega({ entrega }) {
  const [rota, setRota] = useState(null);
  const retirada = { latitude: entrega.latitudeRetirada, longitude: entrega.longitudeRetirada };
  const destino = { latitude: entrega.latitudeEntrega, longitude: entrega.longitudeEntrega };

  useEffect(() => {
    const controller = new AbortController();
    api.getRotaEntrega(entrega.id, controller.signal).then(setRota).catch(() => { /* Mantém a linha reta. */ });
    return () => controller.abort();
  }, [entrega.id]);

  if (!temCoordenadas(retirada) || !temCoordenadas(destino)) return null;
  const links = linksNavegacao(retirada, destino);
  return <section aria-label="Mapa da entrega" className="space-y-3">
    <Mapa className="h-64" label={`Rota da entrega #${entrega.id}`}
      trajeto={rota?.trajeto || [[retirada.latitude, retirada.longitude], [destino.latitude, destino.longitude]]}
      marcadores={[
        { id: 'retirada', ...retirada, tipo: 'retirada', titulo: `Retirada · ${entrega.restauranteNome}` },
        { id: 'entrega', ...destino, tipo: 'entrega', titulo: `Entrega · ${entrega.nomeDestinatario}` },
      ]}/>
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div className="map-legend"><span><i className="dot-retirada"/>Retirada</span><span><i className="dot-entrega"/>Entrega</span>
        {rota && !rota.rotaReal && <span className="text-slate-500">Trajeto aproximado (serviço de rotas indisponível)</span>}</div>
      <div className="flex gap-3 text-xs font-bold">
        <a className="inline-flex items-center gap-1 text-[#C2410C] min-h-9" href={links.googleMaps} target="_blank" rel="noreferrer">Google Maps<ExternalLink size={13}/></a>
        <a className="inline-flex items-center gap-1 text-[#C2410C] min-h-9" href={links.waze} target="_blank" rel="noreferrer">Waze<ExternalLink size={13}/></a>
      </div>
    </div>
  </section>;
}

export default function EntregaDetalhes({ id, entrega, error, onClose }) {
  return <Modal title={`Detalhes da entrega #${id}`} onClose={onClose} size="lg">
    {error && <div role="alert" className="notice notice-error mb-4">{error}</div>}
    {!entrega && !error && <LoadingState compact/>}
    {entrega && <div className="space-y-6">
      <div className="flex justify-between gap-3 items-center"><strong>Entrega #{entrega.id}</strong><StatusBadge status={entrega.status}/></div>
      <MapaDaEntrega entrega={entrega}/>
      <DeliveryRoute entrega={entrega}/>
      <RouteSummary {...entrega}/>
      <div className="detail-grid">
        <div><p><Package size={16}/>Conteúdo</p><strong>{entrega.descricaoConteudo}</strong></div>
        <div><p><UserRound size={16}/>Destinatário</p><strong>{entrega.nomeDestinatario}</strong></div>
        <div><p>Restaurante</p><strong>{entrega.restauranteNome}</strong></div>
        <div><p>Motoboy responsável</p><strong>{entrega.motoboyNome || 'Aguardando aceitação'}</strong></div>
      </div>
      {entrega.referenciaEntrega && <div className="text-sm break-words"><strong>Referência</strong><p className="mt-1 text-slate-600">{entrega.referenciaEntrega}</p></div>}
      {entrega.observacoes && <div className="text-sm break-words"><strong>Observações</strong><p className="mt-1 text-slate-600 whitespace-pre-wrap">{entrega.observacoes}</p></div>}
      <section aria-label="Andamento da entrega">
        <h3 className="text-sm font-bold mb-3">Andamento</h3>
        {entrega.status === 'CANCELADA' ? <p className="text-sm text-slate-600">Solicitação cancelada antes da aceitação.</p>
          : <ol className="delivery-steps">{STEPS.map((status, index) => <li key={status} aria-current={entrega.status === status ? 'step' : undefined} className={index <= STEPS.indexOf(entrega.status) ? 'done' : ''}><span>{index + 1}</span>{({ DISPONIVEL: 'Disponível', ACEITA: 'Aceita', RETIRADA: 'Retirada', EM_ROTA: 'Em rota', ENTREGUE: 'Entregue' })[status]}</li>)}</ol>}
      </section>
      <div className="text-xs text-slate-600 space-y-2 border-t border-[#F0E3D6] pt-4">
        <p className="flex items-center gap-2"><Clock3 size={15}/>Criação: {dateTime(entrega.dataCriacao)}</p>
        <p>Aceitação: {dateTime(entrega.dataAceitacao)}</p>
        <p>Prazo de entrega: {dateTime(entrega.prazoEntrega)}</p>
        <p>Conclusão: {dateTime(entrega.dataConclusao)}</p>
        <DeadlineInfo entrega={entrega}/>
      </div>
    </div>}
    <div className="flex justify-end mt-6"><Button variant="ghost" onClick={onClose}>Fechar</Button></div>
  </Modal>;
}
