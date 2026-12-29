# 📈 AlgaSensors – Temperature Monitoring

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.3-6DB33F?logo=springboot&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-8.14.3-02303A?logo=gradle&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-3-FF6600?logo=rabbitmq&logoColor=white)
![H2](https://img.shields.io/badge/H2-2.3.232-1021FF)

Microsserviço responsável pelo **monitoramento das temperaturas** da plataforma AlgaSensors: histórico, última temperatura e alertas de cada sensor.

## 📑 Sumário

- [💼 Contexto de negócio](#-contexto-de-negócio)
- [🏗️ Papel na arquitetura](#️-papel-na-arquitetura)
- [📨 Mensageria](#-mensageria)
- [🛠️ Tecnologias](#️-tecnologias)
- [✅ Pré-requisitos](#-pré-requisitos)
- [📥 Como baixar](#-como-baixar)
- [🔨 Como compilar](#-como-compilar)
- [🚀 Como executar](#-como-executar)
- [🔌 Endpoints](#-endpoints)
- [🗄️ Banco de dados](#️-banco-de-dados)
- [🧪 Testes](#-testes)
- [📂 Estrutura do projeto](#-estrutura-do-projeto)

## 💼 Contexto de negócio

Antes da plataforma, a AlgaSensors via apenas a temperatura atual de cada sensor. Não havia histórico para analisar tendências, nem aviso quando a temperatura passava do limite aceitável.

Este serviço atende à capacidade de negócio **Monitoramento de Temperaturas**. Ele recebe as leituras, guarda o histórico e compara cada temperatura com os limites definidos para o sensor.

**Regras principais:**

- 💤 O monitoramento de um sensor começa **desativado** e precisa ser ativado explicitamente.
- 📈 Com o monitoramento ativo, cada leitura entra no histórico e atualiza a última temperatura. Com ele desativado, a leitura é ignorada.
- 🔔 Cada sensor pode ter um limite máximo, um mínimo ou os dois. O alerta ocorre quando a temperatura **atinge ou ultrapassa** um deles.
- 📝 Por enquanto, o alerta é apenas registrado no log da aplicação.
- 🔀 Os alertas não dependem do monitoramento: um sensor com limites definidos gera alertas mesmo com o monitoramento desativado.

## 🏗️ Papel na arquitetura

O AlgaSensors é composto por três microsserviços:

| Serviço | Responsabilidade | Porta |
|---|---|---|
| 📡 [Device Management](https://github.com/cadugr/ems-algasensors-device-management) | Cadastro e gestão dos sensores | `8080` |
| ⚙️ [Temperature Processing](https://github.com/cadugr/ems-algasensors-temperature-processing) | Recebimento das temperaturas enviadas pelos sensores | `8081` |
| 📈 **Temperature Monitoring** (este) | Histórico, monitoramento e alertas de temperatura | `8082` |

```mermaid
flowchart LR
    TP[⚙️ Temperature Processing] -->|Publica a leitura| MQ{{🐇 RabbitMQ}}
    MQ -->|Entrega a leitura| TM[📈 Temperature Monitoring]
    DM[📡 Device Management] -->|HTTP: ativar, desativar e consultar monitoramento| TM
    C([Cliente]) -->|HTTP / REST| TM
    TM --> DB[(Banco de dados)]
```

📘 Para a visão completa, consulte o [Design Doc e o diagrama da arquitetura](https://github.com/cadugr/algasensors-platform/tree/main/docs), no repositório principal.

## 📨 Mensageria

As leituras chegam pela exchange `temperature-processing.temperature-received.v1.e`, criada pelo Temperature Processing. Este serviço cria as filas ao iniciar:

| Fila | Finalidade |
|---|---|
| `temperature-monitoring.process-temperature.v1.q` | Gravar o histórico e atualizar a última temperatura |
| `temperature-monitoring.alerting.v1.q` | Comparar a temperatura com os limites de alerta |
| `temperature-monitoring.process-temperature.v1.dlq` | Guardar as mensagens da fila de processamento que falharam |

```mermaid
flowchart LR
    E{{Exchange fanout}} --> P[Fila de processamento]
    E --> A[Fila de alertas]
    P --> H[Histórico e última temperatura]
    P -.->|Falhou nas 3 tentativas| D[Fila de erros]
    A --> L[Verificação dos limites]
```

- 👥 Cada fila tem de 2 a 3 consumidores em paralelo, que recebem até 4 mensagens por vez.
- 🔁 Uma mensagem que falha é processada no máximo 3 vezes, com espera de 10 e depois 20 segundos.
- 📥 Na fila de processamento, a mensagem que continua falhando vai para a fila de erros. Na de alertas, ela é descartada.
- 🧭 Nada consome a fila de erros. Depois de corrigir a causa, é possível devolver as mensagens à fila original pelo painel do RabbitMQ, com o plugin Shovel.

## 🛠️ Tecnologias

| Tecnologia | Uso |
|---|---|
| ☕ Java 21 | Linguagem |
| 🍃 Spring Boot 3.4.3 | Base da aplicação |
| 🌐 Spring Web | API REST |
| 🐇 Spring AMQP e RabbitMQ | Recebimento das leituras |
| 💾 Spring Data JPA e Hibernate | Persistência |
| 🗄️ H2 | Banco de dados em arquivo, para desenvolvimento |
| 🆔 Hypersistence TSID | Identificador dos sensores |
| 🧰 Lombok | Redução de código repetitivo |
| 🐘 Gradle 8.14.3 (wrapper) | Build |
| 🧪 JUnit 5, AssertJ, Mockito e MockMvc | Testes |

## ✅ Pré-requisitos

- **JDK 21**
- **Git**
- **Docker**, para executar o RabbitMQ

Não é preciso instalar o Gradle nem o banco de dados: o wrapper baixa o Gradle, e o H2 roda junto com a aplicação.

> ⚠️ O Gradle 8.14.3 não é compatível com o Java 25. Se ele for o padrão da sua máquina, aponte o `JAVA_HOME` para o JDK 21.

## 📥 Como baixar

**Somente este serviço:**

```bash
git clone https://github.com/cadugr/ems-algasensors-temperature-monitoring.git
cd ems-algasensors-temperature-monitoring
```

**Plataforma completa, com os três serviços** (os submodules usam SSH, então é preciso ter uma chave cadastrada no GitHub):

```bash
git clone --recurse-submodules git@github.com:cadugr/algasensors-platform.git
cd algasensors-platform/microservices/temperature-monitoring
```

## 🔨 Como compilar

```bash
./gradlew build
```

O comando compila, roda os testes e gera o `.jar` em `build/libs`. No Windows, use `gradlew.bat` no lugar de `./gradlew`.

## 🚀 Como executar

**1. Inicie o RabbitMQ.** O [`docker-compose.yml`](https://github.com/cadugr/algasensors-platform/blob/main/docker-compose.yml) fica no repositório principal. Na raiz dele, execute:

```bash
docker compose up -d algasensors-rabbitmq
```

**2. Em um RabbitMQ novo, inicie primeiro o [Temperature Processing](https://github.com/cadugr/ems-algasensors-temperature-processing).** É ele que cria a exchange, e sem ela este serviço não inicia. Depois disso, a ordem só volta a importar se o container for removido, por exemplo com `docker compose down`.

**3. Inicie o serviço**, de uma destas formas:

**Pelo Gradle:**

```bash
./gradlew bootRun
```

**Pelo `.jar`, depois do build:**

```bash
java -jar build/libs/temperature-monitoring-0.0.1-SNAPSHOT.jar
```

**Pelo IntelliJ IDEA:** use a configuração `TemperatureMonitoringApplication`, já incluída na pasta `.run`.

A API fica disponível em `http://localhost:8082`. Para usar outra porta, defina a variável `SERVER_PORT`:

```bash
SERVER_PORT=9092 ./gradlew bootRun
```

> ⚠️ O Device Management procura este serviço na porta `8082`. Em outra porta, ele não consegue ativar nem consultar o monitoramento.

**Erros comuns ao iniciar:**

| Mensagem no log | Causa | Solução |
|---|---|---|
| `Connection refused` | O RabbitMQ não está rodando | Execute `docker compose up -d algasensors-rabbitmq` |
| `NOT_FOUND - no exchange` | A exchange ainda não existe | Inicie antes o Temperature Processing |
| `PRECONDITION_FAILED` | A fila de processamento foi criada por uma versão antiga, sem a fila de erros | Apague a fila pelo painel do RabbitMQ (as mensagens dela serão perdidas) e inicie de novo |

## 🔌 Endpoints

**Monitoramento:**

| Método | Caminho | Descrição | Sucesso |
|---|---|---|---|
| `GET` | `/api/sensors/{sensorId}/monitoring` | Consulta o monitoramento e a última temperatura | `200` |
| `PUT` | `/api/sensors/{sensorId}/monitoring/enable` | Ativa o monitoramento | `204` |
| `DELETE` | `/api/sensors/{sensorId}/monitoring/enable` | Desativa o monitoramento | `204` |

**Histórico:**

| Método | Caminho | Descrição | Sucesso |
|---|---|---|---|
| `GET` | `/api/sensors/{sensorId}/temperatures` | Lista as temperaturas, da mais recente para a mais antiga, com paginação | `200` |

**Alertas:**

| Método | Caminho | Descrição | Sucesso |
|---|---|---|---|
| `GET` | `/api/sensors/{sensorId}/alert` | Consulta os limites de alerta | `200` |
| `PUT` | `/api/sensors/{sensorId}/alert` | Cria ou substitui os limites de alerta | `200` |
| `DELETE` | `/api/sensors/{sensorId}/alert` | Remove os limites de alerta | `204` |

**Respostas de erro:**

- `400`: identificador ou corpo em formato inválido.
- `404`: o sensor não tem limites de alerta definidos.
- `422`: o monitoramento já está ativo.

> 💡 O serviço não verifica se o sensor está cadastrado. Consultar o monitoramento de um sensor desconhecido devolve `enabled: false`, e o histórico vem vazio.

> 🐢 Desativar um monitoramento já desativado demora 10 segundos. É uma lentidão simulada, para testar o limite de espera do Device Management.

### 💬 Exemplos

Ativar o monitoramento:

```bash
curl -X PUT http://localhost:8082/api/sensors/0SMA7Z97FMWMZ/monitoring/enable
```

Definir os limites de alerta. O limite que não for enviado fica sem valor:

```bash
curl -X PUT http://localhost:8082/api/sensors/0SMA7Z97FMWMZ/alert \
  -H "Content-Type: application/json" \
  -d '{
    "maxTemperature": 30.0,
    "minTemperature": 10.0
  }'
```

Resposta:

```json
{
  "id": "0SMA7Z97FMWMZ",
  "maxTemperature": 30.0,
  "minTemperature": 10.0
}
```

Enviar uma temperatura pelo Temperature Processing:

```bash
curl -X POST http://localhost:8081/api/sensors/0SMA7Z97FMWMZ/temperatures/data \
  -H "Content-Type: text/plain" \
  -d "31.5"
```

Consultar o monitoramento:

```bash
curl http://localhost:8082/api/sensors/0SMA7Z97FMWMZ/monitoring
```

Resposta:

```json
{
  "id": "0SMA7Z97FMWMZ",
  "lastTemperature": 31.5,
  "updatedAt": "2026-12-27T16:23:55.903748-03:00",
  "enabled": true
}
```

Como a temperatura passou do limite máximo, o log da aplicação mostra:

```text
Alert Max Temp: SensorId 0SMA7Z97FMWMZ Temp 31.5
```

Consultar o histórico (o padrão é de 10 itens por página):

```bash
curl "http://localhost:8082/api/sensors/0SMA7Z97FMWMZ/temperatures?page=0&size=5"
```

## 🗄️ Banco de dados

Em desenvolvimento, os dados ficam em um arquivo H2 na pasta do usuário: `~/algasensors-temperature-monitoring-db.mv.db`. Eles são mantidos entre as execuções, e o Hibernate cria e atualiza as tabelas ao iniciar.

Com a aplicação rodando, o console do H2 fica em `http://localhost:8082/h2-console`:

| Campo | Valor |
|---|---|
| JDBC URL | `jdbc:h2:file:~/algasensors-temperature-monitoring-db;AUTO_SERVER=TRUE` |
| Usuário e senha | Definidos em [`application.yml`](src/main/resources/application.yml) |

> 💡 Com `AUTO_SERVER=TRUE`, outros programas, como a sua IDE, podem usar essa mesma URL enquanto a aplicação está rodando.

> ⚠️ Esta configuração serve só para desenvolvimento: o console aceita acesso remoto e a senha está no repositório. O Design Doc sugere o PostgreSQL como banco do serviço.

## 🧪 Testes

```bash
./gradlew test
```

O relatório é gerado em `build/reports/tests/test/index.html`. O RabbitMQ é simulado e o banco fica em memória, então nada precisa estar rodando, e os seus dados não são alterados.

## 📂 Estrutura do projeto

```text
src/main/java/com/cadugr/algasensors/temperature_monitoring
├── api
│   ├── config        # Conversão do TSID
│   ├── controller    # Endpoints REST
│   └── model         # Dados de entrada e saída da API e das mensagens
├── domain
│   ├── model         # Monitoramento, histórico, alertas e identificadores
│   ├── repository    # Acesso ao banco de dados
│   └── service       # Regras de monitoramento e de alertas
└── infrastructure
    └── rabbitmq      # Filas, ligações com a exchange e consumidores
```
