# Plano de Redução de Latência na Conversa por Voz — Chispa (Revisado)

Reduzir o tempo entre o momento em que o usuário termina de falar e o início da resposta falada pela IA, deixando a conversa mais ágil sem abrir mão da qualidade da voz Kokoro, preservando a legenda atual e protegendo a estabilidade do overlay e das ações de tarefas.

## User Review & Critical Decisions

> [!IMPORTANT]
> Esta revisão incorpora todos os pontos levantados na análise técnica: estimativas realistas, matching local rigoroso, proteção contra race conditions na reabertura do microfone, política segura para `actions` quando o JSON falhar e keep-alive periódico leve do Kokoro.

- **Confirmado — Silêncio após a fala**: Padrão **Equilibrado (1,2 s)** com seletor de perfil ajustável (**Rápido**, **Equilibrado** e **Paciente**).
- **Confirmado — Qualidade da voz**: **Sempre aguardar a voz Kokoro completa** na conversa por voz (sem troca automática para a voz do sistema por tempo de espera).
- **Confirmado — Otimizações da IA**: **Streaming frase por frase**, **contexto enxuto por turno**, **ações locais conservadoras** e **métricas de debug discretas** (toggle desligado por padrão).
- **Confirmado — Legenda e feedback**: **Nenhuma mudança na legenda** e nenhum bipe/som extra durante o aguardo.
- **Revisado — Keep-alive do Kokoro**: Além do ping ao ligar o modo voz, incluir um **keep-alive periódico leve** enquanto o overlay/modo voz contínuo estiver ativo para reduzir *cold starts* no servidor Hugging Face.
- **Revisado — Reabertura do microfone**: Redução **cautelosa** (evitando race conditions entre Overlay, `SpeechRecognizer` e `AudioRecord` RMS), validada separadamente no overlay e na tela principal.
- **Revisado — Perda de `actions` no fallback de JSON**: Definir política explícita para não perder ações solicitadas pelo usuário quando o modelo responder fora do JSON válido.

---

## 1. Visão Geral e Estimativas Realistas

- **O que entrega**: Menos tempo morto entre fim da fala e primeira frase da IA, mantendo Kokoro como voz única e sem sacrificar precisão nas ações de tarefas.
- **Expectativa realista por cenário**:
  - **Antes (atual)**: **2,2 s a 5,0 s** apenas no endpointing de silêncio + geração completa da IA (com prompt grande e sem streaming) + síntese Kokoro do texto inteiro em uma única requisição.
  - **Comando simples via rota local (sem ambiguidade)**: `~1,2 s` de detecção de silêncio *(no perfil Equilibrado)* + processamento local praticamente instantâneo + tempo de síntese da frase curta no Kokoro *(mais rápido com servidor aquecido; sujeito a espera adicional apenas se houver cold start)*.
  - **Conversa livre / comando complexo (via IA)**: `~1,2 s` de detecção de silêncio + **TTFT da IA** *(tempo até a 1ª palavra chegar)* + **síntese Kokoro da 1ª frase curta** *(mais eventual cold start do servidor Hugging Face, mitigado pelo keep-alive)*.

---

## 2. Experiência do Usuário e Interface

### Fluxos Principais

1. **Perfil de sensibilidade do microfone (Configurações de Voz)**:
   - **Rápido (~0,8 s)**: ideal para comandos curtos e respostas diretas.
   - **Equilibrado (~1,2 s) — Padrão**: bom equilíbrio entre agilidade e pausas naturais.
   - **Paciente (~2,2 s)**: para falas longas e pausadas.
   - O perfil selecionado vale tanto para o overlay flutuante quanto para o modo voz dentro da tela principal de tarefas.

2. **Ações locais conservadoras**:
   - Apenas comandos inequívocos (iniciar/pausar/concluir/desmarcar tarefa com **uma única correspondência clara**, parar alarme, encerrar modo voz ou consulta direta de pendentes) são executados localmente.
   - Qualquer ambiguidade, frase composta, negação ou dúvida **cai automaticamente na IA**, evitando executar a tarefa errada.

3. **Conversa com streaming frase por frase**:
   - A IA é instruída a começar sempre com uma **frase curta e direta** (até ~10–12 palavras).
   - Assim que a primeira frase completa pontuação final, ela entra na **fila progressiva do Kokoro** e começa a sintetizar enquanto a IA ainda escreve o restante.
   - Enquanto a frase 1 toca, a frase 2 já é pré-carregada em paralelo.

4. **Legenda preservada**:
   - Visual, posição e comportamento da legenda permanecem exatamente como estão hoje.

5. **Métricas de debug ultradiscretas**:
   - Interruptor **"Exibir tempos de resposta (Debug)"** em Configurações de Voz (**desligado por padrão**).
   - Quando ligado, exibe apenas um selo compacto e discreto (sem pesar o overlay já denso) com o resumo do último turno: `STT`, `Rota` (`Local` / `IA`), `TTFT`, `TTFA` e `Total`.

### Direção Visual dos Novos Controles

- Segue integralmente o tema Material 3 atual do Chispa, com tokens semânticos, alvos de toque mínimos de **48 dp** e espaçamento na grade de 8 dp.
- Seletor de perfil de silêncio em formato de chips/botões segmentados limpos.
- Selo de debug em uma linha compacta com números tabulares/monoespaçados discretos, aparecendo apenas quando habilitado.

---

## 3. Decisões de Produto e Trade-Offs

- **Decisão 1 — Kokoro sempre completo + pré-aquecimento & keep-alive leve**
  - *Abordagem escolhida*: Manter Kokoro como voz única, disparar ping inicial ao ativar o modo voz e manter um **keep-alive periódico leve** (enquanto o modo voz contínuo ou overlay estiver ativo e ocioso, com intervalo espaçado como ~3–4 min, cancelado ao desativar).
  - *Por quê*: O pool de conexões HTTP já ajuda em rajadas consecutivas, mas não impede o servidor gratuito no Hugging Face de entrar em hibernação entre sessões.
  - *Trade-off*: Pequeno tráfego de ping leve somente enquanto o modo voz estiver ligado; nenhum tráfego em repouso.

- **Decisão 2 — Prompt exigindo frase inicial curta**
  - *Abordagem escolhida*: Incluir instrução explícita no prompt de voz: *"Comece sempre com uma frase curta e direta (até ~10–12 palavras) antes de continuar."*
  - *Por quê*: O streaming só antecipa o áudio se a 1ª frase fechar rápido; frases longas no início anulariam quase todo o ganho.

- **Decisão 3 — Reabertura cautelosa do microfone**
  - *Abordagem escolhida*: Não reduzir agressivamente de imediato os delays atuais (~160–650 ms usados para liberar `AudioRecord` e evitar eco no overlay). Começar com ajuste **conservador** (ex.: ~350–400 ms após fala da IA no overlay e liberação segura entre `AudioRecord` RMS e `SpeechRecognizer`), testando race conditions no overlay e na tela principal antes de apertar mais.
  - *Por quê*: Economizar 150 ms não compensa se causar eco da própria IA ou falha/travamento do microfone no overlay.

- **Decisão 4 — Roteador local extremamente conservador**
  - *Abordagem escolhida*: matching estritamente rigoroso — exigir comando reconhecido + ausência de cláusulas compostas/negativas + **correspondência única exata/normalizada** quando referenciar tarefa (ex.: exatamente 1 tarefa candidata). Se houver 0 ou 2+ candidatas, encaminhar para a IA.
  - *Por quê*: Segurança e precisão valem mais do que economizar 1 segundo executando a tarefa errada.
  - *Regra preservada*: Nunca iniciar tarefa sem pedido explícito do usuário.

- **Decisão 5 — Política explícita quando o JSON da IA falhar**
  - *Abordagem escolhida*:
    1. **Conversa livre / pergunta informativa** (sem indício de comando de tarefa/alarme/agenda/pack): aproveitar o texto natural já recebido imediatamente, **sem 2ª chamada**.
    2. **Fala com provável intenção de ação** (criar, iniciar, pausar, concluir, excluir, editar, agendar, rotina, alarme, pack): **não descartar silenciosamente** — tentar **no máximo 1 extração curta e focada apenas em JSON de `actions`** (ou, se falhar novamente, informar claramente ao usuário que respondeu sem conseguir executar a ação e pedir confirmação).
  - *Por quê*: Evita o pior dos dois mundos (tanto dobrar a latência em conversa casual quanto perder comandos importantes de forma silenciosa).

- **Decisão 6 — Fila progressiva no Kokoro (evolução real da interface)**
  - *Abordagem escolhida*: Como o client atual espera uma lista fechada de frases (`List<String>`) antes de começar, introduzir uma **sessão/fila progressiva produtor-consumidor** que recebe frases à medida que o stream da IA fecha cada sentença (`enqueueSegment`, `markInputComplete`, `cancel`), preservando o pré-carregamento paralelo do próximo áudio e o `ConnectionPool` atual.
  - *Por quê*: É o único jeito de a frase 1 começar a tocar **enquanto** a IA ainda está gerando as frases 2 e 3.

---

## 4. Arquitetura Técnica e Estratégia de Dados *(Referência)*

### Fluxo de Baixa Latência (Pós-Revisão)

```text
┌───────────────────┐   Perfil: Equilibrado 1,2s / Rápido 0,8s / Paciente 2,2s
│  Microfone (STT)  │   (reabertura cautelosa após fala p/ evitar eco e race)
└─────────┬─────────┘
          ▼
┌──────────────────────────────┐     Keep-alive leve (3–4 min) enquanto voz ativa
│  Roteador Local Conservador  │     ┌───────────────────────────────────────────┐
│  (1 candidata exata ou null) │     │ Pré-aquecimento Kokoro (ao ligar modo voz)│
└───────┬──────────────────────┘     └────────────────────┬──────────────────────┘
        │                                                 │
        ├── Comando inequívoco ──► Execução Local ────┐   │
        │                          (resposta curta)   │   │
        │                                             ▼   ▼
        └── Conversa / ambíguo ──► Contexto Enxuto + Prompt ("frase inicial curta")
                                   Streaming SSE (1 frase por vez)
                                          │
                                          ├── Extrator progressivo de 'reply' ────┐
                                          │   (fecha frases na pontuação)         │
                                          │                                       ▼
                                          └── Fim do stream: 'actions'  ┌─────────────────────────┐
                                              (se JSON falhar e houver  │ Fila Progressiva Kokoro │
                                               intenção de ação: retry  │ enqueue() -> prefetch   │
                                               curto só p/ actions ou   │ paralelo -> reprodução  │
                                               aviso explícito)         │ (sempre aguarda Kokoro) │
                                                                        └───────────┬─────────────┘
                                                                                    ▼
                                                                        ┌─────────────────────────┐
                                                                        │ Métricas Debug (Toggle) │
                                                                        │ STT │ Rota │ TTFT │ TTFA│
                                                                        └─────────────────────────┘
```

### Modelo de Estado e Preferências

- **Perfil de escuta por voz** (`SilenceProfile` persistido nas preferências do usuário):
  - `FAST`: ~800 ms de silêncio, extras nativos mais curtos.
  - `BALANCED` *(padrão)*: ~1200 ms de silêncio, tolerante a respirações curtas.
  - `PATIENT`: ~2200 ms de silêncio, modo paciente completo.
- **Toggle de debug** (`showVoiceLatencyDebug: Boolean`, padrão `false`).
- **Métricas do último turno** (`VoiceTurnMetrics` em `StateFlow`):
  - `route`: `LOCAL_FAST_PATH` ou `AI_STREAM`
  - `sttFinalizeMs`: fim da fala até início do processamento
  - `aiFirstTokenMs`: até a 1ª palavra útil da IA (nulo em rota local)
  - `kokoroFirstAudioMs`: envio da 1ª frase ao Kokoro até início efetivo da reprodução
  - `totalLatencyMs`: fim da fala até primeiro som
  - `segmentCount`: quantidade de frases tocadas no turno
  - `jsonRetryTriggered`: se houve retry curto de segurança para recuperar `actions`

### Contrato da Nova Fila Progressiva do Kokoro

- `openProgressiveSession(...)` → inicia o worker em `Dispatchers.IO` com o token de cancelamento atual (garante apenas uma instância falando por vez, respeitando a prioridade do overlay).
- `enqueueSegment(text)` → higieniza e coloca a frase na fila interna; se for a primeira, dispara síntese imediatamente; se já houver áudio tocando, inicia o **pré-carregamento paralelo** da próxima frase.
- `markInputComplete()` → sinaliza fim do stream da IA para o worker concluir após reproduzir a última frase.
- `cancel()` → interrompe chamadas HTTP e `MediaPlayer` imediatamente ao usuário falar/parar.

### Ordem Prática de Implementação (testando Overlay + Tela Principal a cada fase)

1. **Fase 1 — Maior ganho / menor risco**: Perfis de silêncio (`FAST` / `BALANCED` / `PATIENT`) + ajuste cauteloso do delay de reabertura do mic (validando eco e `AudioRecord` RMS) + pré-aquecimento inicial e keep-alive periódico leve do Kokoro.
2. **Fase 2 — Rota local conservadora**: Matching rigoroso anti-ambiguidade para comandos inequívocos (iniciar/pausar/concluir/desmarcar com tarefa única exata, parar alarme, encerrar voz, contagem rápida de pendentes).
3. **Fase 3 — Prompt & contexto enxuto**: Redução do histórico (6–8 trocas) e metadados compactos por padrão (expandidos apenas quando o assunto exigir), instrução explícita de **frase inicial curta** e política de segurança para `actions` quando o JSON falhar.
4. **Fase 4 — Streaming + Fila progressiva do Kokoro + Debug discreto**: Streaming SSE com extrator progressivo de frases, nova sessão/fila produtor-consumidor no Kokoro e selo discreto de métricas ativável via toggle em Configurações.
5. **Validação**: Compilação limpa e checagem de regressão nos fluxos existentes (Lousa, Modo Diário, Packs, timers, alarmes, legenda e overlay).
