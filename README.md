# EzFood — API de intermediação de entregas

**Integrantes:** Artur da Costa, Eduardo M. Gil e Antônio Comin

Trabalho Prático do 3º trimestre: API RESTful em Spring Boot com três entidades, regras de negócio na camada de serviço, DTOs com validação e tratamento global de erros. O projeto inclui um frontend React opcional (pasta `Frontend/`) com mapa real.

## Tema

O EzFood conecta **restaurantes** a **motoboys**. O restaurante escolhe no mapa o endereço do cliente e solicita uma entrega; o backend calcula a rota real, a distância, o tempo estimado e o valor do frete. Os motoboys veem as entregas disponíveis e o primeiro a aceitar assume a corrida. O restaurante acompanha o andamento até a conclusão. Se a entrega for concluída com atraso, o motoboy recebe uma penalidade.

| Papel no enunciado | Entidade no EzFood | Destaques |
|---|---|---|
| Entidade Base 1 | **Restaurante** | CNPJ único, busca por nome (query method), endereço de retirada com coordenadas |
| Entidade Base 2 | **Motoboy** | E-mail único, data de cadastro automática, bloqueio por atraso |
| Entidade Central | **Entrega** | Liga um restaurante e um motoboy; distância, tempo, frete, prazo e status |

## Tecnologias

Java 17, Spring Boot 4.1.1 (Web MVC, Data JPA, Validation, DevTools), H2 em memória e Maven. Para os mapas, serviços gratuitos do OpenStreetMap: **OSRM** (rotas, chamado pelo backend) e **Nominatim** (busca de endereços, chamado pelo frontend). Não é necessária nenhuma chave de API.

Pacotes em `src/main/java/com/example/ezfood`:

```text
controller   → recebe as requisições HTTP e devolve ResponseEntity (sem regra de negócio)
service      → regras de negócio, cálculos e transações (@Transactional)
repository   → interfaces que estendem JpaRepository, com query methods
entity       → entidades JPA (@Entity) e o enum StatusEntrega
dto          → records de entrada/saída com Bean Validation; as entidades nunca são expostas
exception    → GlobalExceptionHandler (@RestControllerAdvice) e exceções da aplicação
config       → parâmetros das regras de negócio lidos do application.properties
```

## Modelo de dados

```text
Restaurante (1) ──< (N) Entrega (N) >── (1) Motoboy
```

- **Restaurante**: `id`, `nome`, `cnpj` (único), `categoria`, `enderecoRetirada`, `latitude`, `longitude`, `ativo`. `@OneToMany(mappedBy = "restaurante")`.
- **Motoboy**: `id`, `nome`, `telefone`, `email` (único), `ativo`, `disponivel`, `dataCadastro` (automática), `bloqueadoAte` (nulo se não estiver bloqueado). `@OneToMany(mappedBy = "motoboy")`.
- **Entrega**: `id`, `restaurante` (`@ManyToOne`, obrigatório), `motoboy` (`@ManyToOne`, preenchido ao aceitar), `descricaoConteudo`, `nomeDestinatario`, `enderecoRetirada` + coordenadas (cópia do restaurante no momento da criação), `enderecoEntrega` + coordenadas, `referenciaEntrega`, `observacoes`, `distanciaKm`, `tempoEstimadoMinutos`, `valorFrete`, `dataCriacao`, `dataAceitacao`, `prazoEntrega`, `dataConclusao`, `atrasada`, `status`.
- `status` usa `@Enumerated(EnumType.STRING)`: `DISPONIVEL`, `ACEITA`, `RETIRADA`, `EM_ROTA`, `ENTREGUE`, `CANCELADA`.
- O esquema é gerado automaticamente pelo Hibernate (`ddl-auto=update`), com chaves estrangeiras e índices por status, restaurante e motoboy.

## Regras de negócio

Todas ficam nos `@Service` (`EntregaService`, `MotoboyService`, `RestauranteService`); os controllers só chamam o serviço e montam o `ResponseEntity`. Os valores numéricos podem ser ajustados no `application.properties` (seção [Configuração](#configuração)).

**RN1 — Disponibilidade/Status.** Só um restaurante **ativo** pode solicitar entregas. Só um motoboy **ativo, disponível e não bloqueado** pode aceitar. Só uma entrega com status `DISPONIVEL` pode ser aceita: a aceitação trava a entrega no banco (`PESSIMISTIC_WRITE`), então, se dois motoboys aceitarem ao mesmo tempo, um recebe 200 e o outro 409.

**RN2 — Limites.** Um motoboy pode ter no máximo **1 entrega ativa** (`ACEITA`, `RETIRADA` ou `EM_ROTA`); a conclusão libera a vaga. Além disso, o destino precisa estar a no máximo **15 km** de rota do restaurante (raio de atendimento).

**RN3 — Cálculos automáticos.** Nenhum destes valores é aceito via JSON; o backend calcula todos:

- **Distância e tempo estimado:** rota real pelas ruas, obtida do OSRM a partir das coordenadas da retirada e do destino.
- **Frete:** `R$ 5,00 + R$ 1,50 × km`, arredondado em centavos. Ex.: 1,45 km → R$ 7,18.
- **Prazo de entrega** (definido na aceitação): `data de aceitação + 15 min de retirada + tempo estimado da rota`.
- Datas de cadastro, criação, aceitação e conclusão; status inicial `DISPONIVEL`; cópia do endereço de retirada (alterar o restaurante depois não muda o histórico).

**RN4 — Penalidade por atraso.** Ao concluir (`ENTREGUE`), se a conclusão passar de `prazoEntrega + 10 min de tolerância`, a entrega fica com `atrasada = true` e o motoboy é **bloqueado por 2 horas** (`bloqueadoAte`). Durante o bloqueio, qualquer tentativa de aceitar uma nova entrega retorna 409. Entregas no prazo ficam com `atrasada = false`.

**Regras complementares.**

- Fluxo de status obrigatório, sem pular, voltar ou repetir etapas:

  ```text
  DISPONIVEL -> ACEITA -> RETIRADA -> EM_ROTA -> ENTREGUE
  DISPONIVEL -> CANCELADA
  ```

  `ACEITA` só é alcançada pelo endpoint de aceitação (que identifica o motoboy). Cancelar só é possível enquanto a entrega está `DISPONIVEL`.
- Restaurante ou motoboy com entregas vinculadas não pode ser excluído (409); o cadastro pode ser desativado com `PUT`.

## Mapa, distância e tempo estimado

1. **Endereço real:** no frontend, o restaurante busca o endereço (Nominatim/OpenStreetMap), escolhe um resultado e pode ajustar o ponto clicando no mapa ou arrastando o marcador. A API recebe o texto do endereço **e** as coordenadas (`latitude`/`longitude`).
2. **Rota:** o `RotaService` consulta o OSRM (`router.project-osrm.org`), que devolve a distância e a duração pelas ruas e o traçado para desenhar no mapa.
3. **Sem internet ou com o OSRM fora do ar:** a entrega nunca deixa de ser criada. O serviço usa a distância em linha reta (fórmula de Haversine) × 1,3 e uma velocidade média de 25 km/h. A resposta indica `rotaReal: false` nesse caso.
4. **Simulação antes de criar:** `GET /entregas/estimativa` devolve distância, tempo, frete e se o destino está dentro do raio, para o frontend mostrar o resultado enquanto o endereço é escolhido.

O frontend também oferece links para abrir a rota no Google Maps e no Waze.

## Executar

Requer **JDK 17+**. A primeira execução baixa as dependências do Maven Central.

```bash
./mvnw spring-boot:run          # Linux/macOS
.\mvnw.cmd spring-boot:run      # Windows (ou: mvn spring-boot:run)
```

API em `http://localhost:8080` (sem prefixo `/api`).

**Console H2:** `http://localhost:8080/h2-console`, JDBC URL `jdbc:h2:mem:ezfood`, usuário `sa`, senha vazia. O banco é em memória: reiniciar a aplicação apaga os dados.

**Frontend (opcional):** com o backend rodando, em outro terminal:

```bash
cd Frontend
npm install
npm run dev
```

Acesse `http://localhost:5173`. O Vite encaminha `/api/...` para `http://localhost:8080`. Mais detalhes em `Frontend/README.md`.

**Postman:** importe `EzFood.postman_collection.json` (na raiz). As requisições estão na ordem de um fluxo completo e salvam os IDs criados em variáveis.

## Endpoints

POST, PUT e PATCH usam `Content-Type: application/json`. Listagens retornam arrays.

| Método | Rota | Descrição | Sucesso |
|---|---|---|---|
| POST | `/restaurantes` | Cadastrar restaurante | 201 |
| GET | `/restaurantes` | Listar todos | 200 |
| GET | `/restaurantes/busca?nome={texto}` | Buscar por nome (parcial, sem diferenciar maiúsculas) | 200 |
| GET | `/restaurantes/{id}` | Buscar por ID | 200 |
| PUT | `/restaurantes/{id}` | Atualizar cadastro completo | 200 |
| DELETE | `/restaurantes/{id}` | Excluir (409 se houver entregas) | 204 |
| GET | `/restaurantes/{id}/entregas` | Entregas do restaurante | 200 |
| POST | `/motoboys` | Cadastrar motoboy | 201 |
| GET | `/motoboys` | Listar todos | 200 |
| GET | `/motoboys/busca?nome={texto}` | Buscar por nome | 200 |
| GET | `/motoboys/{id}` | Buscar por ID | 200 |
| PUT | `/motoboys/{id}` | Atualizar cadastro completo | 200 |
| PATCH | `/motoboys/{id}/disponibilidade` | Ligar/desligar disponibilidade | 200 |
| DELETE | `/motoboys/{id}` | Excluir (409 se houver entregas) | 204 |
| GET | `/motoboys/{id}/entregas` | Entregas do motoboy | 200 |
| POST | `/entregas` | Criar entrega (IDs + destino no JSON) | 201 |
| GET | `/entregas` | Listar todas | 200 |
| GET | `/entregas/disponiveis` | Entregas aguardando motoboy | 200 |
| GET | `/entregas/estimativa?restauranteId=&latitude=&longitude=` | Simular distância, tempo e frete | 200 |
| GET | `/entregas/{id}` | Buscar por ID | 200 |
| GET | `/entregas/{id}/rota` | Traçado da rota para o mapa | 200 |
| PATCH | `/entregas/{id}/aceitar` | Motoboy aceita a entrega | 200 |
| PATCH | `/entregas/{id}/status` | Avançar etapa ou cancelar | 200 |

## Exemplos

Os IDs, horários e distâncias abaixo são ilustrativos. Use os IDs devolvidos pela API.

**Cadastrar restaurante** — `POST /restaurantes`

```json
{
  "nome": "EzFood Burgers",
  "cnpj": "12.345.678/0001-90",
  "categoria": "Hamburgueria",
  "enderecoRetirada": "Avenida Paulista, 1578 - Bela Vista, São Paulo - SP",
  "latitude": -23.561414,
  "longitude": -46.655881,
  "ativo": true
}
```

O CNPJ pode ter pontuação; é gravado só com os 14 dígitos. O mesmo corpo é usado no `PUT` (para desativar, envie `"ativo": false`).

**Cadastrar motoboy** — `POST /motoboys`

```json
{ "nome": "Ana Silva", "telefone": "11999999999", "email": "ana@example.com", "ativo": true, "disponivel": true }
```

Resposta 201 com `id`, `dataCadastro` gerada pelo servidor e `bloqueadoAte: null`.

**Simular** — `GET /entregas/estimativa?restauranteId=1&latitude=-23.5874&longitude=-46.6576`

```json
{
  "distanciaKm": 4.12,
  "tempoEstimadoMinutos": 9,
  "valorFrete": 11.18,
  "raioMaximoKm": 15.0,
  "dentroDoRaio": true,
  "rotaReal": true,
  "trajeto": [[-23.561414, -46.655881], [-23.5701, -46.6563], [-23.5874, -46.6576]]
}
```

**Criar entrega** — `POST /entregas`

```json
{
  "restauranteId": 1,
  "descricaoConteudo": "Duas marmitas e uma bebida",
  "nomeDestinatario": "João Souza",
  "enderecoEntrega": "Parque Ibirapuera, Portão 3 - Vila Mariana, São Paulo - SP",
  "latitudeEntrega": -23.5874,
  "longitudeEntrega": -46.6576,
  "referenciaEntrega": "Em frente ao portão",
  "observacoes": "Ligar ao chegar"
}
```

Resposta 201 (resumida): `status: "DISPONIVEL"`, `motoboyId: null`, `distanciaKm`, `tempoEstimadoMinutos`, `valorFrete`, `dataCriacao` e a cópia do endereço/coordenadas de retirada. Campos como `status`, `distanciaKm` ou `valorFrete` enviados no JSON são ignorados.

**Aceitar** — `PATCH /entregas/1/aceitar` com `{"motoboyId": 1}`. Retorna a entrega com `status: "ACEITA"`, `dataAceitacao` e `prazoEntrega`.

**Avançar etapas** — `PATCH /entregas/1/status`, uma chamada por etapa: `{"status": "RETIRADA"}`, depois `{"status": "EM_ROTA"}` e `{"status": "ENTREGUE"}`. A última preenche `dataConclusao` e `atrasada`. Para cancelar uma entrega ainda disponível: `{"status": "CANCELADA"}`.

## Erros

| Código | Quando |
|---|---|
| 400 | Falha de validação do DTO, JSON malformado, enum inexistente, parâmetro ausente ou com tipo errado |
| 404 | Registro ou rota inexistente |
| 405 | Verbo HTTP não suportado na rota |
| 409 | Regra de negócio violada, CNPJ/e-mail duplicado, exclusão bloqueada ou disputa concorrente |

Todas as respostas de erro têm o mesmo formato, montado pelo `GlobalExceptionHandler`:

```json
{
  "dataHora": "2026-12-01T21:01:00",
  "status": 409,
  "erro": "Conflict",
  "mensagem": "Motoboy bloqueado até 01/12 às 23:01 por atraso em entrega anterior."
}
```

Em erros de validação, a mensagem lista os campos, por exemplo: `latitudeEntrega: é obrigatória; selecione o endereço no mapa`.

## Configuração

Em `src/main/resources/application.properties`:

| Propriedade | Padrão | Uso |
|---|---|---|
| `ezfood.entregas.taxa-base` | 5.00 | Frete mínimo (RN3) |
| `ezfood.entregas.valor-por-km` | 1.50 | Valor por km (RN3) |
| `ezfood.entregas.raio-maximo-km` | 15 | Raio de atendimento (RN2) |
| `ezfood.entregas.minutos-retirada` | 15 | Margem de retirada no prazo (RN3) |
| `ezfood.entregas.tolerancia-atraso-minutos` | 10 | Tolerância antes da penalidade (RN4) |
| `ezfood.entregas.horas-bloqueio` | 2 | Duração do bloqueio (RN4) |
| `ezfood.rotas.osrm-habilitado` | true | Desligue para usar só a estimativa em linha reta |
| `ezfood.rotas.osrm-url` | https://router.project-osrm.org | Servidor OSRM |

**Dica para demonstrar a RN4:** use `minutos-retirada=0` e `tolerancia-atraso-minutos=0`, aceite uma entrega curta e conclua alguns minutos depois do `prazoEntrega`. O motoboy passa a receber 409 ao tentar aceitar outra entrega.

## Testes

```bash
./mvnw test
```

- `EzFoodApiTests`: testes de integração com MockMvc e H2 separado, OSRM desligado e um relógio controlado que simula a passagem do tempo. Cobrem cadastros, buscas, cálculos de distância/tempo/frete/prazo, raio máximo, penalidade por atraso (inclusive os limites da tolerância), bloqueio e liberação do motoboy, todas as 36 combinações de transição de status, exclusões bloqueadas, validações, códigos HTTP e aceitações simultâneas.
- `CalculosDeEntregaTests`: testes unitários da fórmula de Haversine, da estimativa sem OSRM, do fallback quando o OSRM não responde e do cálculo do frete.
- `EzFoodApplicationTests`: carregamento do contexto.

## Limitações

- Não há autenticação: o frontend apenas seleciona um perfil para demonstração. Antes de publicar seria preciso autenticação e autorização.
- O OSRM e o Nominatim públicos são gratuitos e servem para demonstração, com limite de uso (cerca de 1 requisição por segundo). O perfil de rota é o de carro, uma aproximação para motos.
- O H2 em memória é destinado ao desenvolvimento; não há paginação nas listagens.
