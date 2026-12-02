# EzFood — frontend

Interface React para a API EzFood: restaurantes solicitam entregas escolhendo o destino num mapa real, e motoboys aceitam e acompanham as corridas. Todos os dados vêm da API Spring Boot; não há dados fictícios embutidos.

## Tecnologias

React 19, Vite 6, Tailwind CSS 4, Lucide React e **Leaflet** com mapas do **OpenStreetMap**. A busca de endereços usa o **Nominatim** (OpenStreetMap). Nenhum serviço exige chave de API, mas os mapas e a busca precisam de internet.

## Executar

Inicie o backend na raiz do repositório (`./mvnw spring-boot:run` ou `.\mvnw.cmd spring-boot:run`). Em outro terminal:

```bash
cd Frontend
npm install
npm run dev
```

Acesse **http://localhost:5173**. O Vite encaminha `/api/...` para `http://localhost:8080` (configurado em `vite.config.js`), então não é preciso configurar CORS. `VITE_API_BASE=/api` já é o padrão (veja `.env.example`).

No PowerShell, se a política de execução bloquear o `npm`, use `npm.cmd`. Use `npm install` (e não `npm ci`) na primeira vez, para registrar o Leaflet no `package-lock.json`.

## Mapa e endereços reais

- **Cadastro do restaurante:** o endereço de retirada é buscado pelo nome (rua, número, bairro e cidade) e confirmado no mapa. Também é possível clicar no mapa, arrastar o marcador ou usar a localização do navegador.
- **Nova entrega:** o mapa mostra o restaurante e o destino. Assim que o destino é escolhido, a API calcula a rota real e a tela mostra **distância, tempo estimado e frete**, com o trajeto desenhado. Destinos fora do raio de atendimento são sinalizados antes do envio.
- **Detalhes da entrega:** mapa com retirada, destino e trajeto, além de links para abrir a rota no **Google Maps** ou no **Waze**.
- **Cards e tabelas:** distância, tempo e frete de cada entrega; prazo para entregas em andamento; selo de "Entregue com atraso" ou "Entregue no prazo".
- O texto do endereço pode ser complementado (número, apartamento). As coordenadas vêm sempre do ponto marcado no mapa. Ao mover o marcador, a tela sugere o endereço do novo ponto sem apagar o que foi digitado.

A busca só acontece ao clicar em **Buscar** ou pressionar Enter, como pede a política de uso do Nominatim (sem autocompletar a cada tecla).

## Perfis e telas

A tela inicial permite escolher **Restaurante** ou **Motoboy**, selecionar um cadastro existente ou criar um novo. A escolha fica no `localStorage` (chave `ezfood.perfil`). **Isso não é login:** é um modo de demonstração.

**Restaurante:** visão geral com totais, minhas entregas (busca e filtros), nova entrega com mapa, detalhes, cancelamento enquanto a entrega está disponível, e meu cadastro (edição com mapa, ativação/desativação e exclusão).

**Motoboy:** entregas disponíveis com distância e frete, entrega ativa com o botão da próxima etapa, histórico e cadastro. O botão de aceitar fica bloqueado quando o motoboy está inativo, indisponível, com entrega ativa ou **bloqueado por atraso** (a tela informa até quando).

No celular há navegação inferior; no desktop, menu lateral. Os painéis se atualizam a cada 5 segundos, com pausa quando a aba fica oculta.

## Estrutura

```text
src/lib/api.js                 cliente HTTP da API (todas as rotas)
src/lib/geo.js                 busca de endereços (Nominatim) e links de navegação
src/lib/format.js              formatação de datas, km, minutos e moeda; regras de exibição
src/components/Mapa.jsx        mapa Leaflet com marcadores e trajeto
src/components/SeletorEndereco.jsx  busca + mapa + confirmação do endereço
src/components/EntityModal.jsx formulários de restaurante, motoboy e entrega
```

## Build e testes

```bash
npm run build
npm test
```

Os testes usam o executor nativo do Node e cobrem o cliente HTTP (incluindo estimativa, rota e exclusão), a formatação, a sessão, o bloqueio do motoboy e a conversão dos resultados do Nominatim para o padrão brasileiro de endereço.

## Limitações

- Sem autenticação: qualquer pessoa pode escolher qualquer perfil.
- Os serviços públicos do OpenStreetMap (mapas, Nominatim e OSRM) são gratuitos e destinados a uso leve. Sem internet, o mapa não carrega e a busca de endereços não funciona; a API continua calculando a distância em linha reta.
- O H2 do backend é em memória: reiniciar o backend apaga os cadastros e a tela volta para a seleção de perfil.
