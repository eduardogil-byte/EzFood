import { useEffect, useRef, useState } from 'react';
import { Check, Loader2, LocateFixed, MapPin, Search } from 'lucide-react';
import Mapa from './Mapa';
import { buscarEnderecos, enderecoDoPonto, temCoordenadas } from '../lib/geo';

/**
 * Escolha de um endereço real: busca no OpenStreetMap, seleção do resultado e ajuste do ponto no mapa.
 * valor = { endereco, latitude, longitude }. O texto pode ser complementado (número, apartamento);
 * as coordenadas vêm sempre do mapa.
 */
export default function SeletorEndereco({ label, valor, onChange, origem, trajeto, tipo = 'entrega', disabled }) {
  const [busca, setBusca] = useState('');
  const [resultados, setResultados] = useState(null);
  const [carregando, setCarregando] = useState(false);
  const [erro, setErro] = useState('');
  const [sugestao, setSugestao] = useState('');
  const pedido = useRef(null);
  const selecionado = temCoordenadas(valor);

  useEffect(() => () => pedido.current?.abort(), []);

  function novoPedido() {
    pedido.current?.abort();
    pedido.current = new AbortController();
    return pedido.current.signal;
  }

  async function pesquisar() {
    if (busca.trim().length < 3) { setErro('Digite pelo menos 3 caracteres para buscar.'); return; }
    const signal = novoPedido();
    setCarregando(true); setErro(''); setResultados(null);
    try {
      const lista = await buscarEnderecos(busca, { perto: origem, signal });
      setResultados(lista);
      if (!lista.length) setErro('Nenhum endereço encontrado. Inclua rua, número e cidade.');
    } catch (e) {
      if (!signal.aborted) setErro(e.message);
    } finally {
      if (!signal.aborted) setCarregando(false);
    }
  }

  function escolher(item) {
    onChange({ endereco: item.endereco, latitude: item.latitude, longitude: item.longitude });
    setResultados(null); setSugestao(''); setErro('');
  }

  // Clique ou arraste no mapa: guarda o ponto exato e sugere o endereço daquele local.
  async function moverPara(latitude, longitude) {
    if (disabled) return;
    const atual = valor?.endereco || '';
    onChange({ endereco: atual, latitude, longitude });
    setSugestao('');
    const signal = novoPedido();
    try {
      const texto = await enderecoDoPonto(latitude, longitude, signal);
      if (signal.aborted || !texto) return;
      if (!atual.trim()) onChange({ endereco: texto, latitude, longitude });
      else if (texto !== atual) setSugestao(texto);
    } catch (e) {
      if (!signal.aborted) setErro(e.message);
    }
  }

  function minhaLocalizacao() {
    if (!navigator.geolocation) { setErro('Seu navegador não permite obter a localização.'); return; }
    setErro('');
    navigator.geolocation.getCurrentPosition(
      (pos) => moverPara(pos.coords.latitude, pos.coords.longitude),
      () => setErro('Não foi possível obter sua localização. Busque o endereço pelo nome.'),
      { enableHighAccuracy: true, timeout: 10000 },
    );
  }

  const marcadores = [];
  if (temCoordenadas(origem)) marcadores.push({ id: 'origem', ...origem, tipo: 'retirada', titulo: origem.titulo || 'Retirada' });
  if (selecionado) marcadores.push({ id: 'ponto', latitude: valor.latitude, longitude: valor.longitude, tipo, titulo: label, arrastavel: !disabled });

  return <fieldset className="space-y-3" disabled={disabled}>
    <legend className="field-label">{label}</legend>
    <div className="flex gap-2">
      <div className="relative flex-1 min-w-0">
        <Search size={17} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-[#a3a8aa]" aria-hidden="true"/>
        <input className="input-base !pl-10" value={busca} onChange={(e) => setBusca(e.target.value)}
          onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); pesquisar(); } }}
          placeholder="Rua, número, bairro e cidade" aria-label={`Buscar ${label.toLowerCase()}`} autoComplete="off"/>
      </div>
      <button type="button" className="btn-ghost" onClick={pesquisar} disabled={carregando}>
        {carregando ? <Loader2 size={16} className="animate-spin"/> : <Search size={16}/>}Buscar
      </button>
    </div>

    {resultados?.length > 0 && <ul className="address-results" aria-label="Endereços encontrados">
      {resultados.map((r) => <li key={r.id}><button type="button" onClick={() => escolher(r)}>
        <MapPin size={16} className="shrink-0 mt-0.5 text-[#C2410C]"/>
        <span className="min-w-0"><strong className="block break-words">{r.endereco}</strong><span className="block text-xs text-slate-500 break-words">{r.descricao}</span></span>
      </button></li>)}
    </ul>}

    {erro && <p className="text-xs text-red-700" role="alert">{erro}</p>}

    <Mapa marcadores={marcadores} trajeto={trajeto} onClique={moverPara}
      onArrastar={(_id, lat, lng) => moverPara(lat, lng)} className="h-60" label={`Mapa: ${label}`}/>
    <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
      <span>{selecionado ? 'Arraste o marcador ou clique no mapa para ajustar o ponto exato.' : 'Busque o endereço ou clique no mapa para marcar o local.'}</span>
      <button type="button" className="inline-flex items-center gap-1.5 font-bold text-[#C2410C] min-h-9" onClick={minhaLocalizacao}>
        <LocateFixed size={15}/>Usar minha localização
      </button>
    </div>

    {sugestao && <div className="notice !py-3 items-center">
      <span>Endereço deste ponto: <strong>{sugestao}</strong></span>
      <button type="button" className="underline font-bold shrink-0" onClick={() => { onChange({ ...valor, endereco: sugestao }); setSugestao(''); }}>Usar</button>
    </div>}

    {selecionado && <label className="block">
      <span className="field-label"><span className="inline-flex items-center gap-1.5"><Check size={15} className="text-[#32935f] shrink-0"/>Endereço confirmado (inclua número e complemento)</span></span>
      <textarea className="input-base" rows={2} maxLength={500} required value={valor.endereco || ''}
        onChange={(e) => onChange({ ...valor, endereco: e.target.value })}/>
      <span className="text-[11px] text-slate-400 mt-1 block">Coordenadas: {valor.latitude.toFixed(6)}, {valor.longitude.toFixed(6)}</span>
    </label>}
  </fieldset>;
}
