# Ordens de Serviço API 🔧

[![CI](https://github.com/Sparrowcide05-cay/ordens-servico-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Sparrowcide05-cay/ordens-servico-api/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-red)
![Sem dependências](https://img.shields.io/badge/depend%C3%AAncias%20em%20produ%C3%A7%C3%A3o-0-brightgreen)
![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-green)

**API REST e painel web para controlar ordens de serviço (OS) de uma assistência
técnica de celulares e computadores.**

O sistema acompanha cada aparelho desde a entrada na loja até a entrega:
diagnóstico, orçamento, aprovação do cliente, espera por peça e reparo. Cada
mudança fica registrada no histórico.

O projeto foi escrito em **Java 21 puro, sem frameworks**: servidor HTTP, roteador,
leitor e escritor de JSON e persistência foram implementados do zero usando só a
biblioteca padrão. A ideia é mostrar como essas peças funcionam por dentro, peças
que frameworks como o Spring escondem.

![Painel web](docs/painel.png)

## Funcionalidades

- **Fluxo de status validado** (máquina de estados): uma OS não pula etapas e não
  vai para aprovação sem orçamento.
  ```
  ABERTA → EM_ANALISE → AGUARDANDO_APROVACAO → EM_REPARO → PRONTA → ENTREGUE
                                 └──→ AGUARDANDO_PECA ──┘
  (qualquer etapa ativa → CANCELADA)
  ```
- **Histórico** de cada mudança, com data, hora e observação.
- **Orçamento** em `BigDecimal`, sem erro de arredondamento com dinheiro.
- **Busca e filtros** por cliente, aparelho, número ou status.
- **Painel** com totais por status e valores em andamento e entregues.
- **Persistência em arquivo JSON** com gravação atômica: uma queda de energia não corrompe os dados.
- **Painel web responsivo** em HTML, CSS e JavaScript puros.
- **Erros padronizados**: `400` dados inválidos, `404` não encontrada, `405` método errado, `409` transição proibida, `413` corpo grande demais.

## Como rodar

Precisa do **Java 21** e do **Maven**.

```bash
git clone https://github.com/Sparrowcide05-cay/ordens-servico-api
cd ordens-servico-api
mvn package
java -jar target/ordens-servico-api.jar
```

Depois, abra **http://localhost:8080**.

| Variável | Para que serve | Padrão |
|---|---|---|
| `PORTA` | Porta HTTP | `8080` |
| `ARQUIVO_DADOS` | Arquivo onde as ordens ficam salvas | `dados/ordens.json` |

Com Docker:

```bash
docker build -t ordens-servico .
docker run -p 8080:8080 -v ordens:/dados ordens-servico
```

## API

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/api/ordens?status=&q=` | Lista as OS (mais recentes primeiro) |
| `POST` | `/api/ordens` | Abre uma nova OS |
| `GET` | `/api/ordens/{id}` | Detalhes e histórico |
| `PATCH` | `/api/ordens/{id}/status` | Muda de etapa |
| `PUT` | `/api/ordens/{id}/orcamento` | Define o valor e o diagnóstico |
| `GET` | `/api/resumo` | Totais para o painel |
| `GET` | `/api/saude` | Verificação de saúde do serviço |

<details>
<summary><b>Exemplo de uso com curl</b></summary>

```bash
# Abrir uma OS
curl -X POST localhost:8080/api/ordens -H "Content-Type: application/json" -d '{
  "cliente": "Maria Souza",
  "telefone": "(34) 99999-1111",
  "tipo": "CELULAR",
  "aparelho": "Samsung Galaxy S23",
  "defeitoRelatado": "Tela trincada após queda"
}'

# Analisar, orçar e mandar para aprovação
curl -X PATCH localhost:8080/api/ordens/1/status -d '{"status":"EM_ANALISE"}'
curl -X PUT   localhost:8080/api/ordens/1/orcamento -d '{"valor":890,"diagnostico":"Troca de tela AMOLED"}'
curl -X PATCH localhost:8080/api/ordens/1/status -d '{"status":"AGUARDANDO_APROVACAO"}'

# Tentar pular etapa → 409
curl -X PATCH localhost:8080/api/ordens/1/status -d '{"status":"ENTREGUE"}'
# {"erro":"não é possível passar de AGUARDANDO_APROVACAO para ENTREGUE; permitidos: [AGUARDANDO_PECA, EM_REPARO, CANCELADA]","status":409}
```
</details>

## Arquitetura

```
src/main/java/io/github/sparrowcide05/ordens/
├── Aplicacao.java              # ponto de entrada e configuração
├── dominio/                    # regras de negócio (não sabem nada de HTTP)
│   ├── OrdemServico.java
│   ├── OrdemServicoService.java
│   └── StatusOS.java           # máquina de estados
├── persistencia/               # interface Repositorio + memória + arquivo JSON
├── http/                       # HttpServer do JDK, roteador e tratamento de erros
└── json/                       # leitor e escritor de JSON
src/main/resources/web/         # painel em HTML, CSS e JS
```

- **Camadas separadas:** o domínio não depende de HTTP nem de arquivo. Trocar o
  JSON por um banco de dados é só criar outra implementação de `Repositorio`.
- **Threads virtuais** (Java 21) para atender as requisições.
- **Relógio injetável** (`Clock`), para testar datas sem depender da hora real.

## Testes

```bash
mvn test
```

São 25 testes com JUnit 5:

- testes unitários do JSON, da máquina de estados e das regras de negócio;
- teste de persistência, que reinicia o repositório e confere se os dados voltaram;
- testes de ponta a ponta, que sobem o servidor numa porta livre e fazem requisições HTTP reais.

O CI roda tudo a cada push no GitHub Actions.

## Próximos passos

- [ ] Autenticação de usuários (atendente × técnico)
- [ ] Banco de dados (SQLite ou PostgreSQL)
- [ ] Aviso ao cliente por WhatsApp quando a OS ficar pronta
- [ ] Impressão do comprovante da OS em PDF

## Licença

[MIT](LICENSE) © Cayo José César Santos Cortes
