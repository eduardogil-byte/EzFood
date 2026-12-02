import test from 'node:test';
import assert from 'node:assert/strict';
import { GeoError, buscarEnderecos, enderecoDoPonto, formatarEndereco, linksNavegacao, parametrosBusca, temCoordenadas } from '../src/lib/geo.js';

const resultadoNominatim = {
  place_id: 123, lat: '-23.5614', lon: '-46.6558', name: 'MASP',
  display_name: 'MASP, 1578, Avenida Paulista, Bela Vista, São Paulo, Região Metropolitana de São Paulo, São Paulo, 01310-200, Brasil',
  address: {
    house_number: '1578', road: 'Avenida Paulista', suburb: 'Bela Vista', city: 'São Paulo',
    state: 'São Paulo', 'ISO3166-2-lvl4': 'BR-SP', postcode: '01310-200', country: 'Brasil',
  },
};

test('endereço do OpenStreetMap é formatado no padrão brasileiro', () => {
  assert.equal(formatarEndereco(resultadoNominatim), 'Avenida Paulista, 1578 - Bela Vista, São Paulo - SP, 01310-200');
  assert.equal(formatarEndereco({ display_name: 'Somente texto' }), 'Somente texto');
  assert.equal(formatarEndereco({ name: 'Praça', address: { town: 'Paraty', state: 'Rio de Janeiro' } }), 'Praça, Paraty - Rio de Janeiro');
});

test('busca é restrita ao Brasil e prioriza a região do restaurante', () => {
  const params = parametrosBusca('  Rua Augusta 100 ', { latitude: -23.5, longitude: -46.6 });
  assert.equal(params.q, 'Rua Augusta 100');
  assert.equal(params.countrycodes, 'br');
  assert.equal(params['accept-language'], 'pt-BR');
  assert.equal(params.viewbox, [-46.6 - 0.35, -23.5 + 0.35, -46.6 + 0.35, -23.5 - 0.35].join(','));
  assert.equal(parametrosBusca('Rua').viewbox, undefined);
});

test('resultados viram endereço e coordenadas numéricas', async (t) => {
  let url;
  t.mock.method(globalThis, 'fetch', async (u) => { url = u; return Response.json([resultadoNominatim, { lat: 'x', lon: 'y' }]); });
  const [item, ...resto] = await buscarEnderecos('masp');
  assert.match(url, /^https:\/\/nominatim\.openstreetmap\.org\/search\?/);
  assert.equal(resto.length, 0);
  assert.deepEqual({ ...item, descricao: undefined }, {
    id: '123', endereco: 'Avenida Paulista, 1578 - Bela Vista, São Paulo - SP, 01310-200', descricao: undefined, latitude: -23.5614, longitude: -46.6558,
  });
});

test('clique no mapa consulta o endereço reverso', async (t) => {
  let url;
  t.mock.method(globalThis, 'fetch', async (u) => { url = u; return Response.json(resultadoNominatim); });
  assert.equal(await enderecoDoPonto(-23.56, -46.65), 'Avenida Paulista, 1578 - Bela Vista, São Paulo - SP, 01310-200');
  assert.match(url, /\/reverse\?lat=-23.56&lon=-46.65/);
});

test('erros do serviço de mapas viram mensagens legíveis', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => new Response('', { status: 429 }));
  await assert.rejects(buscarEnderecos('rua'), (e) => e instanceof GeoError && /Aguarde/.test(e.message));
  t.mock.restoreAll();
  t.mock.method(globalThis, 'fetch', async () => { throw new TypeError('Failed to fetch'); });
  await assert.rejects(buscarEnderecos('rua'), (e) => e instanceof GeoError && /internet/.test(e.message));
});

test('links de navegação e validação de coordenadas', () => {
  const links = linksNavegacao({ latitude: -23.56, longitude: -46.65 }, { latitude: -23.55, longitude: -46.66 });
  assert.equal(links.googleMaps, 'https://www.google.com/maps/dir/?api=1&origin=-23.56,-46.65&destination=-23.55,-46.66&travelmode=driving');
  assert.equal(links.waze, 'https://waze.com/ul?ll=-23.55,-46.66&navigate=yes');
  assert.equal(temCoordenadas({ latitude: 0, longitude: 0 }), true);
  assert.equal(temCoordenadas({ latitude: null, longitude: 1 }), false);
  assert.equal(temCoordenadas(undefined), false);
});
