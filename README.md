# Serviço Auditor de DLQ (Dead Letter Queue)



## Sobre o projeto

Este serviço tem como responsabilidade única e exclusiva auditar mensagens que falharam durante o processamento em outros microsserviços e foram redirecionadas para uma fila DLQ (Dead Letter Queue) no AWS SQS. Ao consumir essas mensagens, o serviço as persiste em banco de dados para rastreabilidade, possibilitando análise posterior de falhas, reprocessamento e geração de alertas.

A simplicidade do objetivo consumir da DLQ, persistir e registrar não reduz a importância de uma arquitetura bem definida. Pelo contrário, um serviço de auditoria tende a crescer em complexidade ao longo do tempo (novos destinos de persistência, novos formatos de mensagem, integrações com sistemas de monitoramento), o que torna a escolha arquitetural ainda mais crítica.



## Arquitetura Hexagonal (Ports and Adapters)

### O que é a arquitetura hexagonal?

A Arquitetura Hexagonal, também conhecida como Ports and Adapters (Portas e Adaptadores), foi proposta por Alistair Cockburn em 2005. Seu princípio central é isolar completamente o núcleo da aplicação (a lógica de negócio) de qualquer detalhe técnico externo banco de dados, filas de mensagens, frameworks web, APIs externas.

A metáfora do hexágono representa que a aplicação possui múltiplos lados, e cada lado pode receber ou enviar dados. Para cada lado existe uma porta (uma interface que define o contrato) e um adaptador (a implementação concreta desse contrato para uma tecnologia específica).

```
                        ┌─────────────────────────┐
                        │   ADAPTADORES DE ENTRADA  │
              HTTP  ──► │  AuditoriaController      │
              SQS   ──► │  DlqSqsListener           │
                        └────────────┬────────────┘
                                     │ porta de entrada
                        ┌────────────▼────────────┐
                        │       DOMÍNIO             │
                        │  AuditarMensagemUseCase   │
                        │  AuditarMensagemService   │
                        │  AuditoriaMensagem        │
                        └────────────┬────────────┘
                                     │ porta de saída
                        ┌────────────▼────────────┐
                        │  ADAPTADORES DE SAÍDA    │
              JPA   ◄── │  AuditoriaPersistencia   │
                        │  Adapter                  │
                        └─────────────────────────┘
```



## Estrutura do projeto

```
src/
└── main/java/com/exemplo/auditor/
    ├── domain/
    │   └── AuditoriaMensagem.java
    ├── application/
    │   ├── port/
    │   │   ├── in/
    │   │   │   └── AuditarMensagemUseCase.java
    │   │   └── out/
    │   │       └── AuditoriaPersistenciaPort.java
    │   └── service/
    │       └── AuditarMensagemService.java
    └── infrastructure/
        ├── in/
        │   ├── sqs/
        │   │   └── DlqSqsListener.java
        │   └── rest/
        │       └── AuditoriaController.java
        └── out/
            ├── persistence/
            │   ├── AuditoriaPersistenciaAdapter.java
            │   ├── AuditoriaMensagemEntity.java
            │   └── AuditoriaJpaRepository.java
            └── mapper/
                └── AuditoriaMapper.java
```



## Fluxo completo de uma mensagem

O caminho percorrido por uma mensagem desde a fila até o banco de dados segue sempre a mesma direção de fora para dentro, e depois de dentro para fora respeitando os limites definidos pelas portas:

```
AWS SQS (DLQ)
     │
     ▼
DlqSqsListener          ← adaptador de entrada: recebe a mensagem bruta
     │  converte para AuditoriaMensagem (domínio)
     ▼
AuditarMensagemUseCase  ← porta de entrada: contrato que o domínio expõe
     │
     ▼
AuditarMensagemService  ← implementação do use case: aplica regras de negócio
     │  chama a porta de saída
     ▼
AuditoriaPersistenciaPort ← porta de saída: contrato que a infraestrutura deve cumprir
     │
     ▼
AuditoriaPersistenciaAdapter ← adaptador de saída: implementação concreta com JPA
     │  converte AuditoriaMensagem → AuditoriaMensagemEntity
     ▼
Banco de Dados (H2 / PostgreSQL)
```

Para consultas via HTTP o fluxo de entrada é diferente, mas o núcleo permanece idêntico:

```
Cliente HTTP
     │
     ▼
AuditoriaController     ← adaptador de entrada REST
     │
     ▼
AuditarMensagemUseCase  ← mesma porta, mesmo domínio
     │
     ▼
AuditarMensagemService + AuditoriaPersistenciaAdapter
```



## Detalhamento de cada camada

### `domain/`

É o coração da aplicação. Aqui vivem os modelos de negócio puros, sem nenhuma anotação de framework. A classe `AuditoriaMensagem` representa o conceito de negócio de uma mensagem auditada ela sabe o que é uma mensagem válida, quais seus atributos obrigatórios e quais invariantes devem ser respeitadas. Este pacote não possui nenhuma dependência externa apenas Java puro.

Manter o domínio livre de frameworks é a garantia de que a lógica de negócio pode ser lida, testada e evoluída sem qualquer fricção técnica. Um desenvolvedor novo no projeto consegue entender as regras de auditoria lendo apenas este pacote.

### `application/port/in/`

Contém as interfaces que definem o que o serviço pode fazer, ou seja, os casos de uso que o mundo externo pode acionar. `AuditarMensagemUseCase` define o contrato: *"dado uma mensagem da DLQ, auditea"*.

Qualquer adaptador de entrada seja o listener SQS ou um controller REST se comunica com o domínio exclusivamente através dessas interfaces, nunca chamando serviços diretamente. Isso garante que trocar ou adicionar um mecanismo de entrada não exige nenhuma alteração no domínio.

### `application/port/out/`

Contém as interfaces que definem o que o domínio precisa do mundo externo. `AuditoriaPersistenciaPort` declara: *"eu preciso salvar uma auditoria"*. O domínio não sabe que existe JPA, H2 ou qualquer banco de dados ele apenas declara o contrato de que precisa de alguém capaz de persistir dados.

Esse é o ponto central da inversão de dependência: o domínio não depende da infraestrutura; a infraestrutura depende do domínio.

### `application/service/`

São as implementações dos use cases. `AuditarMensagemService` orquestra a lógica: valida a mensagem, aplica regras de negócio e chama a port de saída para persistir. Esta classe depende apenas de interfaces, nunca de implementações concretas.

Isso é fundamental para a testabilidade: o service pode ser testado com mocks simples das ports, sem nenhuma infraestrutura real.

### `infrastructure/in/sqs/`

O adaptador SQS é quem realmente se conecta à fila da AWS. O `DlqSqsListener` usa a anotação `@SqsListener` do Spring Cloud AWS, recebe a mensagem bruta, a transforma no modelo de domínio e delega para o use case.

Se amanhã a fila mudar de SQS para RabbitMQ ou Kafka, apenas este arquivo precisa mudar. O domínio permanece intocado.

### `infrastructure/in/rest/`

O adaptador REST expõe endpoints HTTP para consulta das auditorias persistidas. Como o listener SQS, ele fala exclusivamente com as portas de entrada, sem conhecer os serviços internos diretamente.

Ter dois adaptadores de entrada completamente independentes um assíncrono (SQS) e um síncrono (HTTP) é exatamente o cenário para o qual a arquitetura hexagonal foi projetada. Ambos conversam com o mesmo domínio sem que o domínio saiba da existência de nenhum deles.

### `infrastructure/out/persistence/`

O adaptador de persistência é a implementação concreta da `AuditoriaPersistenciaPort`. A classe `AuditoriaPersistenciaAdapter` implementa a interface definida no domínio, utiliza o `AuditoriaJpaRepository` do Spring Data e converte entre a entidade JPA (`AuditoriaMensagemEntity`) e o modelo de domínio (`AuditoriaMensagem`).

Separar a entidade JPA do modelo de domínio é uma decisão deliberada e importante. A entidade JPA é um detalhe de infraestrutura cheio de anotações (`@Entity`, `@Table`, `@Column`, `@GeneratedValue`) que não deve contaminar o domínio. Se o domínio precisar evoluir (novos atributos de negócio), isso não força mudanças no schema do banco, e viceversa.

### `infrastructure/out/mapper/`

Responsável pela conversão entre camadas. O `AuditoriaMapper` converte `AuditoriaMensagem` (domínio) ↔ `AuditoriaMensagemEntity` (JPA).

Centralizar esse mapeamento em uma classe dedicada evita lógica de conversão espalhada pelos adaptadores e torna as transformações testáveis de forma completamente isolada. É um detalhe pequeno, mas que faz grande diferença à medida que o número de campos cresce.



## Justificativa detalhada das Escolhas Arquiteturais

### Por que Arquitetura Hexagonal para este serviço?

Ao analisar o contexto deste serviço, três características se destacaram e direcionaram a escolha pela arquitetura hexagonal:

#### 1. Múltiplos adaptadores de entrada com naturezas completamente distintas

Este serviço possui dois tipos de entrada radicalmente diferentes: um listener assíncrono de fila SQS e uma API REST síncrona. Em uma arquitetura em camadas tradicional (Controller → Service → Repository), seria tentador criar um `AuditoriaService` que ambos chamam diretamente.

O problema é que isso acopla a lógica de negócio às particularidades de cada entrada. O service começaria a receber tipos diferentes de parâmetros, ou pior, cada adaptador passaria a conhecer os detalhes de implementação do outro.

Com a arquitetura hexagonal, ambos os adaptadores falam com a mesma porta de entrada (`AuditarMensagemUseCase`), e o use case não sabe nem precisa saber se foi acionado por uma mensagem SQS ou por uma requisição HTTP. Isso torna o código do domínio completamente agnóstico ao mecanismo de entrega.

#### 2. Isolamento da infraestrutura AWS SQS

O AWS SQS é uma dependência externa crítica, mas instável do ponto de vista do desenvolvimento. Em ambiente local, mockamos a fila; em testes de integração, simulamos com LocalStack; em produção, ela é real.

Se a lógica de negócio regras de auditoria, validações de mensagem, enriquecimento de dados estivesse acoplada diretamente ao `@SqsListener`, seria impossível testála sem subir uma fila real ou um mock complexo de infraestrutura.

Com a separação em adaptador, o `DlqSqsListener` vira um detalhe técnico trivialmente substituível, e o `AuditarMensagemService` pode ser testado com um simples objeto Java sem nenhuma dependência de infraestrutura AWS. Isso reduz drasticamente o tempo de execução dos testes e elimina a fragilidade causada por dependências externas em testes unitários.

#### 3. Inversão de dependência e proteção contra rotatividade tecnológica

Este serviço usa H2 em memória hoje uma escolha pragmática para desenvolvimento e testes. Em produção, a tendência natural é migrar para PostgreSQL, RDS ou até mesmo um banco de dados NoSQL dependendo do volume de mensagens auditadas.

Com a arquitetura hexagonal, essa migração é uma troca de adaptador: criase um novo `AuditoriaPersistenciaAdapter` para o novo banco, registrase no contexto Spring, e o domínio não precisa ser tocado. Não há `@Column(name="...")`, nem queries JPA, nem nenhuma anotação de banco de dados contaminando `AuditoriaMensagem`.

Sem essa separação, uma mudança de banco de dados seria uma cirurgia invasiva no core da aplicação um risco técnico desnecessário para um serviço crítico de auditoria.

#### 4. Testabilidade como cidadão de primeira classe

A escolha pela arquitetura hexagonal não é apenas sobre organização de código é fundamentalmente sobre testabilidade. A estrutura de ports permite três níveis de teste completamente independentes:

Testes unitários do domínio: testam `AuditoriaMensagem` e `AuditarMensagemService` com mocks das ports. Zero infraestrutura, execução em milissegundos.
Testes de integração dos adaptadores: testam `AuditoriaPersistenciaAdapter` com H2 real, verificando que o mapeamento JPA funciona corretamente sem envolver a lógica de negócio.
Testes de contrato dos adaptadores de entrada: testam `DlqSqsListener` verificando que ele transforma corretamente a mensagem SQS no modelo de domínio, sem precisar de lógica de negócio real.

Essa separação evita o antipadrão de testes que testam tudo ao mesmo tempo e, portanto, não testam nada de forma isolada.

#### 5. Legibilidade e onboarding

A estrutura de pastas da arquitetura hexagonal é autoexplicativa. Um desenvolvedor novo no projeto consegue, em poucos minutos, entender:

O que o serviço faz (pasta `domain/` e `application/port/in/`)
O que o serviço precisa (pasta `application/port/out/`)
Como ele recebe dados (pasta `infrastructure/in/`)
Como ele persiste dados (pasta `infrastructure/out/`)

Em uma arquitetura em camadas, essa separação de responsabilidades tenderia a se perder com o tempo, resultando em services com dezenas de injeções de dependência e responsabilidades misturadas.



### Por que não usar arquitetura em camadas (MVC tradicional)?

A arquitetura MVC tradicional (Controller → Service → Repository) seria mais simples inicialmente, mas apresenta um problema estrutural sério para este serviço: ela cria dependências de cima para baixo em todas as camadas, fazendo com que a lógica de negócio (camada Service) dependa diretamente da tecnologia de infraestrutura (JPA, SQS).

Em um serviço de auditoria, onde a confiabilidade e testabilidade das regras de registro são críticas, ter o domínio contaminado por detalhes de framework seria um risco técnico inaceitável. Além disso, a MVC tradicional não oferece uma resposta clara para o problema de múltiplos adaptadores de entrada seria necessário criar convenções próprias que, sem disciplina, tendem a se degradar com o tempo.

### Por que não usar Clean Architecture (Robert C. Martin)?

A Clean Architecture é uma evolução da hexagonal com mais camadas (Entities, Use Cases, Interface Adapters, Frameworks). Para um serviço de escopo bem definido como este auditor de DLQ, o nível de abstração da Clean Architecture introduziria uma burocracia desnecessária sem ganho proporcional: mais pacotes, mais interfaces, mais conversores, para um serviço que tem um único caso de uso central.

A Arquitetura Hexagonal oferece o equilíbrio ideal entre isolamento do domínio e simplicidade operacional para este contexto.

### Por que não usar CQRS?

O CQRS (Command Query Responsibility Segregation) seria uma alternativa interessante dado que o serviço possui operações de escrita (consumo da DLQ → persistência) e leitura (API REST) bem separadas. No entanto, para o volume e complexidade atual do serviço, o CQRS adicionaria complexidade de infraestrutura (dois modelos de dados, sincronização de projeções) sem benefício tangível. A arquitetura hexagonal já resolve o problema de separação de adaptadores de forma mais simples, e uma eventual migração para CQRS no futuro seria facilitada exatamente pelo isolamento que a hexagonal já provê.



### Por que o H2 como banco de dados?

O H2 em memória foi escolhido deliberadamente para as fases iniciais do serviço por três razões:

Zero dependências externas: o serviço pode ser executado localmente com um único comando, sem Docker, sem instâncias de banco de dados externas.
Testes rápidos e determinísticos: os testes de integração sobem um banco em memória em milissegundos, com estado limpo a cada execução.
Substituição trivial: graças ao isolamento proporcionado pela arquitetura hexagonal, migrar para PostgreSQL ou RDS é uma questão de trocar o adaptador de persistência e ajustar as configurações de datasource. A camada de domínio nunca viu o H2 ela apenas conhece a `AuditoriaPersistenciaPort`.



### Por que separar `AuditoriaMensagemEntity` de `AuditoriaMensagem`?

Esta é uma das decisões mais importantes e mais questionadas da arquitetura. A tentação de usar a entidade JPA diretamente no domínio é grande, pois elimina a necessidade do mapper. No entanto, essa economia tem um custo alto:

A entidade JPA precisa ser mutável (o JPA exige isso para o dirty checking), enquanto os modelos de domínio deveriam idealmente ser imutáveis.
Anotações como `@Entity`, `@Table`, `@GeneratedValue`, `@Column` são contratos com o banco de dados, não com a lógica de negócio.
Qualquer mudança de schema (renomear coluna, adicionar índice) não deveria forçar revisão nas regras de negócio.
Usar a entidade JPA como modelo de domínio cria um acoplamento bidirecional implícito entre a camada de negócio e o banco de dados.

O custo do `AuditoriaMapper` é pequeno e previsível. O custo de misturar as duas responsabilidades é grande e cresce com o tempo.


## Idempotência e Tratamento de Erros

### Idempotência

O serviço trata a possibilidade de receber a mesma mensagem mais de uma vez cenário comum em sistemas de filas (atleastonce delivery). Cada mensagem processada é identificada por um `messageId` único fornecido pelo SQS. Antes de persistir, o adaptador verifica se já existe um registro com aquele `messageId`, evitando duplicatas na base de auditoria.

### Tratamento de falhas no processamento

Se o processamento de uma mensagem falhar dentro deste próprio serviço auditor, a mensagem retorna para a fila e será reprocessada de acordo com a política de retry configurada no SQS. Após esgotar as tentativas, o SQS pode encaminhar para uma DLQ de segundo nível (DLQ da DLQ), que deve ser monitorada por alertas operacionais.

### Reprocessamento manual

O endpoint REST exposto pelo `AuditoriaController` permite consultar mensagens persistidas com status de falha. O reprocessamento pode ser acionado manualmente via API, que republica a mensagem original na fila de origem para ser reprocessada pelo microsserviço responsável.



## Autor

Karlos Henryque  
Arquitetura de Software