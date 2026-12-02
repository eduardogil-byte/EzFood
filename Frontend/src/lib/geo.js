// Geocodificação com o Nominatim (OpenStreetMap): transforma texto em coordenadas e vice-versa.
// Política de uso: no máximo 1 requisição por segundo e sem autocompletar enquanto digita,
// por isso a busca só acontece quando a pessoa clica em "Buscar" ou pressiona Enter.
// https://operations.osmfoundation.org/policies/nominatim/
const NOMINATIM = 'https://nominatim.openstreetmap.org';
const PAIS = 'br';
const RAIO_PREFERENCIA_GRAUS = 0.35; // ~35 km ao redor do restaurante ao buscar o destino

export class GeoError extends Error {}

async function consultar(path, params, signal) {
  const controller = new AbortController();
  const abort = () => controller.abort();
  if (signal?.aborted) abort();
  signal?.addEventListener('abort', abort, { once: true });
  const timeout = setTimeout(abort, 10000);
  try {
    const response = await fetch(`${NOMINATIM}${path}?${new URLSearchParams(params)}`, {
      signal: controller.signal, headers: { Accept: 'application/json' },
    });
    if (response.status === 429) throw new GeoError('Muitas buscas seguidas. Aguarde alguns segundos e tente de novo.');
    if (!response.ok) throw new GeoError('O serviço de mapas não respondeu. Tente novamente em instantes.');
    return await response.json();
  } catch (error) {
    if (error instanceof GeoError || signal?.aborted) throw error;
    throw new GeoError('Não foi possível consultar o mapa. Verifique a conexão com a internet.');
  } finally {
    clearTimeout(timeout);
    signal?.removeEventListener('abort', abort);
  }
}

/** Monta um endereço no padrão brasileiro: "Rua, número - Bairro, Cidade - UF, CEP". */
export function formatarEndereco(item) {
  const a = item?.address;
  if (!a) return item?.display_name || '';
  const rua = a.road || a.pedestrian || a.footway || a.residential || a.path || a.square;
  const logradouro = [rua || item.name, a.house_number].filter(Boolean).join(', ');
  const bairro = a.suburb || a.neighbourhood || a.quarter || a.city_district || a.district;
  const cidade = a.city || a.town || a.village || a.municipality;
  const uf = (a['ISO3166-2-lvl4'] || '').split('-')[1] || a.state;
  const texto = [
    [logradouro, bairro].filter(Boolean).join(' - '),
    [cidade, uf].filter(Boolean).join(' - '),
    a.postcode,
  ].filter(Boolean).join(', ');
  return texto || item.display_name || '';
}

function converter(item) {
  return {
    id: String(item.place_id ?? `${item.lat},${item.lon}`),
    endereco: formatarEndereco(item),
    descricao: item.display_name || '',
    latitude: Number(item.lat),
    longitude: Number(item.lon),
  };
}

/** Parâmetros da busca. Com "perto", dá preferência a resultados próximos (sem excluir os demais). */
export function parametrosBusca(texto, perto) {
  const params = {
    q: texto.trim(), format: 'jsonv2', addressdetails: '1', limit: '6', countrycodes: PAIS, 'accept-language': 'pt-BR',
  };
  if (perto && Number.isFinite(perto.latitude) && Number.isFinite(perto.longitude)) {
    const d = RAIO_PREFERENCIA_GRAUS;
    params.viewbox = [perto.longitude - d, perto.latitude + d, perto.longitude + d, perto.latitude - d].join(',');
  }
  return params;
}

export async function buscarEnderecos(texto, { perto, signal } = {}) {
  const lista = await consultar('/search', parametrosBusca(texto, perto), signal);
  return (Array.isArray(lista) ? lista : []).map(converter).filter((r) => Number.isFinite(r.latitude) && Number.isFinite(r.longitude));
}

/** Endereço aproximado de um ponto clicado no mapa. As coordenadas exatas do clique são mantidas. */
export async function enderecoDoPonto(latitude, longitude, signal) {
  const item = await consultar('/reverse', {
    lat: String(latitude), lon: String(longitude), format: 'jsonv2', addressdetails: '1', zoom: '18', 'accept-language': 'pt-BR',
  }, signal);
  if (!item || item.error) return null;
  return formatarEndereco(item);
}

export const temCoordenadas = (ponto) => Number.isFinite(ponto?.latitude) && Number.isFinite(ponto?.longitude);

/** Links de navegação para o motoboy (Google Maps e Waze). */
export function linksNavegacao(origem, destino) {
  const p = (ponto) => `${ponto.latitude},${ponto.longitude}`;
  return {
    googleMaps: `https://www.google.com/maps/dir/?api=1&origin=${p(origem)}&destination=${p(destino)}&travelmode=driving`,
    waze: `https://waze.com/ul?ll=${p(destino)}&navigate=yes`,
  };
}
