import { useEffect, useRef, useState } from 'react';
import { Loader2, MapPin } from 'lucide-react';
import { api } from '../lib/api';
import { km } from '../lib/format';
import { temCoordenadas } from '../lib/geo';
import { FormField, Modal, ModalActions } from './UI';
import { RouteSummary } from './EntregaCard';
import SeletorEndereco from './SeletorEndereco';

function initialValues(type, entity) {
  if (type === 'restaurante') return {
    nome: entity?.nome || '', cnpj: entity?.cnpj || '', categoria: entity?.categoria || '', ativo: entity?.ativo ?? true,
    local: { endereco: entity?.enderecoRetirada || '', latitude: entity?.latitude, longitude: entity?.longitude },
  };
  if (type === 'motoboy') return {
    nome: entity?.nome || '', telefone: entity?.telefone || '', email: entity?.email || '',
    ativo: entity?.ativo ?? true, disponivel: entity?.disponivel ?? true,
  };
  return { descricaoConteudo: '', nomeDestinatario: '', referenciaEntrega: '', observacoes: '', local: { endereco: '' } };
}

const OPTIONAL = ['referenciaEntrega', 'observacoes'];

function buildPayload(type, form) {
  const text = (value) => (typeof value === 'string' ? value.trim() : value);
  if (type === 'restaurante') return {
    nome: text(form.nome), cnpj: text(form.cnpj), categoria: text(form.categoria), ativo: form.ativo,
    enderecoRetirada: text(form.local.endereco), latitude: form.local.latitude, longitude: form.local.longitude,
  };
  if (type === 'motoboy') return {
    nome: text(form.nome), telefone: text(form.telefone), email: text(form.email), ativo: form.ativo, disponivel: form.disponivel,
  };
  return {
    descricaoConteudo: text(form.descricaoConteudo), nomeDestinatario: text(form.nomeDestinatario),
    enderecoEntrega: text(form.local.endereco), latitudeEntrega: form.local.latitude, longitudeEntrega: form.local.longitude,
    referenciaEntrega: text(form.referenciaEntrega) || null, observacoes: text(form.observacoes) || null,
  };
}

/** Distância, tempo e frete calculados pelo backend enquanto o destino é escolhido no mapa. */
function useEstimativa(enabled, restauranteId, local) {
  const [state, setState] = useState({ estimativa: null, loading: false, error: '' });
  const lat = local?.latitude;
  const lng = local?.longitude;
  useEffect(() => {
    if (!enabled || !Number.isFinite(lat) || !Number.isFinite(lng)) {
      setState({ estimativa: null, loading: false, error: '' });
      return undefined;
    }
    const controller = new AbortController();
    setState((old) => ({ ...old, loading: true, error: '' }));
    const timer = setTimeout(() => {
      api.estimarEntrega(restauranteId, lat, lng, controller.signal)
        .then((estimativa) => setState({ estimativa, loading: false, error: '' }))
        .catch((err) => { if (!controller.signal.aborted) setState({ estimativa: null, loading: false, error: err.message }); });
    }, 350);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [enabled, restauranteId, lat, lng]);
  return state;
}

export default function EntityModal({ type, entity, profile, onSave, onClose }) {
  const [form, setForm] = useState(() => initialValues(type, entity));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const savingRef = useRef(false);
  const edit = Boolean(entity);
  const delivery = type === 'entrega';
  const { estimativa, loading: estimating, error: estimateError } = useEstimativa(delivery, profile?.id, form.local);
  const title = delivery ? 'Nova entrega' : `${edit ? 'Editar' : 'Cadastrar'} ${type}`;
  const set = (key, value) => setForm((old) => ({ ...old, [key]: value }));
  const close = () => { if (!savingRef.current) onClose(); };

  async function submit(event) {
    event.preventDefault();
    if (savingRef.current) return;
    setError('');
    const payload = buildPayload(type, form);
    if (Object.entries(payload).some(([key, value]) => typeof value === 'string' && !OPTIONAL.includes(key) && !value)) {
      setError('Preencha os campos obrigatórios sem usar apenas espaços.');
      return;
    }
    if (form.local && (!temCoordenadas(form.local) || !form.local.endereco.trim())) {
      setError('Selecione o endereço no mapa: busque pelo nome ou clique no local exato.');
      return;
    }
    if (delivery) {
      if (!profile?.ativo) { setError('Restaurante inativo. Ative seu cadastro para solicitar uma entrega.'); return; }
      if (estimativa && !estimativa.dentroDoRaio) { setError(`Endereço fora da área de entrega (máximo ${km(estimativa.raioMaximoKm)}).`); return; }
      payload.restauranteId = profile.id;
    }
    savingRef.current = true;
    setSaving(true);
    try { await onSave(type, payload, entity); }
    catch (err) { setError(err.message || 'Não foi possível salvar.'); }
    finally { savingRef.current = false; setSaving(false); }
  }

  const input = (key, label, maxLength, options = {}) => <FormField label={label}>
    <input className="input-base" name={key} value={form[key]} onChange={(e) => set(key, key === 'cnpj' ? e.target.value.replace(/\D/g, '') : e.target.value)} required maxLength={maxLength} {...options}/>
  </FormField>;
  const toggle = (key, label) => <label className="toggle-row">
    <span className="font-semibold text-sm">{label}</span>
    <input className="switch" type="checkbox" checked={form[key]} onChange={(e) => set(key, e.target.checked)}/>
  </label>;
  const origem = delivery && temCoordenadas(profile) ? { latitude: profile.latitude, longitude: profile.longitude, titulo: `Retirada · ${profile.nome}` } : null;

  return <Modal title={title} subtitle={delivery ? 'Escolha o destino no mapa para calcular distância, tempo e frete.' : 'Mantenha seus dados atualizados.'} onClose={close} size={type === 'motoboy' ? 'md' : 'lg'}>
    <form className="space-y-4" onSubmit={submit} aria-busy={saving}>
      <fieldset disabled={saving} className="space-y-4">
        {type === 'restaurante' && <>
          {input('nome', 'Nome do restaurante', 255, { autoComplete: 'organization', autoFocus: true })}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {input('cnpj', 'CNPJ', 14, { inputMode: 'numeric', pattern: '[0-9]{14}', title: 'Informe os 14 dígitos do CNPJ.' })}
            {input('categoria', 'Categoria', 255)}
          </div>
          <SeletorEndereco label="Endereço de retirada" tipo="retirada" valor={form.local} onChange={(local) => set('local', local)}/>
          {toggle('ativo', 'Restaurante ativo')}
        </>}
        {type === 'motoboy' && <>
          {input('nome', 'Nome completo', 255, { autoComplete: 'name', autoFocus: true })}
          {input('telefone', 'Telefone', 30, { type: 'tel', autoComplete: 'tel' })}
          {input('email', 'E-mail', 255, { type: 'email', autoComplete: 'email' })}
          {toggle('ativo', 'Cadastro ativo')}
          {toggle('disponivel', 'Disponível para entregas')}
        </>}
        {delivery && <>
          {input('descricaoConteudo', 'Descrição do conteúdo', 500, { autoFocus: true })}
          {input('nomeDestinatario', 'Nome do destinatário', 255)}
          <div className="flex items-start gap-2 p-3 rounded-xl bg-[#FFF7ED] text-sm"><MapPin size={18} className="shrink-0 text-[#C2410C] mt-0.5"/><div><strong>Retirada no restaurante</strong><p className="text-slate-600 break-words mt-1">{profile?.enderecoRetirada}</p></div></div>
          <SeletorEndereco label="Endereço de entrega" tipo="entrega" valor={form.local} onChange={(local) => set('local', local)}
            origem={origem} trajeto={estimativa?.trajeto}/>
          <div aria-live="polite">
            {estimating && <p className="flex items-center gap-2 text-xs text-slate-500"><Loader2 size={14} className="animate-spin"/>Calculando rota…</p>}
            {!estimating && estimateError && <p className="text-xs text-red-700">{estimateError}</p>}
            {!estimating && estimativa && <div className="space-y-2">
              <RouteSummary {...estimativa}/>
              {!estimativa.dentroDoRaio && <div className="notice notice-error" role="alert">Fora da área de entrega: o limite é {km(estimativa.raioMaximoKm)} a partir do restaurante.</div>}
              {!estimativa.rotaReal && <p className="text-xs text-slate-500">Serviço de rotas indisponível: distância estimada em linha reta.</p>}
            </div>}
          </div>
          <FormField label="Referência (opcional)"><input className="input-base" name="referenciaEntrega" value={form.referenciaEntrega} onChange={(e) => set('referenciaEntrega', e.target.value)} maxLength={500}/></FormField>
          <FormField label="Observações (opcional)"><textarea className="input-base" name="observacoes" value={form.observacoes} onChange={(e) => set('observacoes', e.target.value)} maxLength={1000} rows={3}/></FormField>
        </>}
      </fieldset>
      {error && <div className="notice notice-error" role="alert">{error}</div>}
      <ModalActions onCancel={close} saving={saving} submitLabel={delivery ? 'Solicitar entrega' : edit ? 'Salvar alterações' : 'Criar cadastro'}/>
    </form>
  </Modal>;
}
