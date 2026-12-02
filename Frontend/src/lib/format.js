export const dateTime = (value) => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleString('pt-BR', {
    day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
  });
};
export const time = (value) => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
};
export const initials = (value = '') => value.trim().split(/\s+/).slice(0, 2).map((v) => v[0] || '').join('').toUpperCase() || 'EF';
export const number = (value) => new Intl.NumberFormat('pt-BR').format(value || 0);
export const km = (value) => value == null ? '—'
  : `${new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 1, maximumFractionDigits: 2 }).format(value)} km`;
export const minutes = (value) => {
  if (value == null) return '—';
  if (value < 60) return `${value} min`;
  const rest = value % 60;
  return `${Math.floor(value / 60)} h${rest ? ` ${rest} min` : ''}`;
};
export const money = (value) => value == null ? '—'
  : new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(value);
export const STATUS = {
  DISPONIVEL: { label: 'Disponível', tone: 'amber' },
  ACEITA: { label: 'Aceita', tone: 'blue' },
  RETIRADA: { label: 'Retirada', tone: 'purple' },
  EM_ROTA: { label: 'Em rota', tone: 'purple' },
  ENTREGUE: { label: 'Entregue', tone: 'green' },
  CANCELADA: { label: 'Cancelada', tone: 'gray' },
};
export const NEXT_STATUS = { ACEITA: 'RETIRADA', RETIRADA: 'EM_ROTA', EM_ROTA: 'ENTREGUE' };
export const NEXT_LABEL = { ACEITA: 'Confirmar retirada', RETIRADA: 'Iniciar rota', EM_ROTA: 'Concluir entrega' };
export const ACTIVE_STATUSES = ['ACEITA', 'RETIRADA', 'EM_ROTA'];
export const isActive = (entrega) => ACTIVE_STATUSES.includes(entrega.status);
export const canCancel = (entrega) => entrega.status === 'DISPONIVEL';
export const isBlocked = (profile, now = new Date()) => Boolean(profile?.bloqueadoAte && new Date(profile.bloqueadoAte) > now);
export const canAccept = (profile, entregas, now = new Date()) =>
  Boolean(profile?.ativo && profile?.disponivel && !isBlocked(profile, now) && !entregas.some(isActive));
export const newestFirst = (entregas) => [...entregas].sort((a, b) => new Date(b.dataCriacao) - new Date(a.dataCriacao) || b.id - a.id);
