# Plano de produção: vozes Kokoro no Chispa

## Objetivo

Disponibilizar Kokoro-82M aos usuários do Chispa na web e no Android, sem remover a
voz do sistema nem o fallback offline. O seletor pretendido tem três opções:

1. **Kokoro atual** — serviço Python do Chispa (`scripts/kokoro_server.py`).
2. **Kokoro-FastAPI** — serviço compatível com a API de áudio da OpenAI.
3. **Voz do sistema** — síntese do sistema operacional ou do navegador.

As duas opções Kokoro usam a mesma família de modelo, mas serviços diferentes. Elas
só devem aparecer como escolhas separadas se ambos os serviços forem mantidos,
hospedados e testados. Kokoro-FastAPI não é, por si só, um segundo modelo ou uma voz
de qualidade diferente.

## Estado conhecido

- O Android persiste atualmente `KOKORO` ou `SYSTEM` em DataStore. A web persiste
  `kokoro` ou `system`.
- Ambos já têm um caminho para selecionar Kokoro e recorrer à voz do sistema quando
  necessário. O modo contínuo e o barge-in devem ser preservados.
- A rota web `/api/tts` encaminha para um único endpoint configurado por
  `KOKORO_TTS_ENDPOINT` (ou `KOKORO_TTS_URL`), com modelo e chave opcionais.
- O Android chama a URL configurada em `CHISPA_TTS_URL`, normalmente a rota web
  `/api/tts`; não deve chamar diretamente um provedor público.
- `scripts/kokoro_server.py` fornece `/v1/audio/speech`, gera WAV em CPU e serializa
  a inferência. O Kokoro-FastAPI testado localmente forneceu MP3.
- O Kokoro-FastAPI está confirmado apenas no Docker local. Seu endereço
  `127.0.0.1:8880` não é acessível pela Vercel nem pelos aparelhos dos usuários.
- Ainda falta um endpoint público de produção configurado e validado de ponta a
  ponta. A execução local não equivale a uma integração de produção.
- O player Android grava a resposta em um arquivo com extensão `.mp3`; antes de
  disponibilizar dois provedores, alinhar os formatos aceitos ou escolher a extensão
  pelo `Content-Type`.

## Decisões de produto e operação

Antes de provisionar infraestrutura, confirmar:

- Se as três opções acima devem realmente aparecer no seletor. Se apenas um serviço
  Kokoro for operar em produção, oferecer uma opção **Voz Kokoro** e manter os dois
  serviços como alternativas internas é mais simples para o usuário.
- Qual opção Kokoro será o padrão. Recomendação: definir o padrão somente depois de
  o provedor escolhido cumprir os critérios de latência e disponibilidade.
- Quantos pedidos simultâneos são esperados e qual é o orçamento mensal. Esses
  valores determinam o tamanho e o custo da instância; este plano não fixa SKU ou
  preço sem consultar disponibilidade atual.
- Se os dois serviços Kokoro terão endpoints de produção separados. Uma escolha
  disponível no app não pode apontar para um serviço local, desligado ou sem
  capacidade.

## Arquitetura proposta

### Fluxo da web

1. A preferência do usuário seleciona um modo Kokoro; o cliente envia texto, voz,
   idioma e identificador do provedor para `/api/tts`. No modo Voz do sistema, usa
   Web Speech API diretamente, sem chamar a rota.
2. A rota valida texto, voz, idioma e provedor. Ela escolhe o endpoint usando uma
   lista fixa de provedores configurada no servidor; nunca aceita uma URL arbitrária
   enviada pelo cliente.
3. A rota encaminha a solicitação ao Kokoro selecionado e devolve áudio com o
   `Content-Type` correto.
4. Se Kokoro estiver indisponível, a interface usa Web Speech API, preserva a
   preferência escolhida e apresenta um aviso não bloqueante. Não registra o texto
   falado em logs.

### Fluxo do Android

1. DataStore persiste o modo selecionado.
2. Para qualquer um dos dois modos Kokoro, o app chama o endpoint HTTPS do Chispa
   (`CHISPA_TTS_URL`), que encaminha ao serviço configurado.
3. O app reproduz o áudio e interrompe imediatamente geração/reprodução no barge-in.
   O Modo Conversa contínua permanece funcional.
4. Sem rede, com timeout, resposta inválida ou falha de reprodução, o Android usa
   `TextToSpeech`. A seleção do usuário não é alterada silenciosamente.
5. A opção Voz do sistema usa `TextToSpeech` diretamente e não faz chamada de rede.

### Contrato comum

- Usar HTTPS entre Vercel e os serviços de TTS.
- Restringir a rota `/api/tts` a identificadores conhecidos dos dois provedores
  remotos, por exemplo `kokoro_python` e `kokoro_fastapi`. O modo `system` é tratado
  localmente pelos clientes e não chama essa rota.
- Padronizar a resposta dos dois serviços Kokoro em MP3, ou tratar corretamente WAV
  e MP3 em todos os clientes.
- Manter seleção de voz e idioma explícita, validada e compatível com as vozes
  realmente instaladas. Idiomas não suportados devem produzir erro claro e acionar
  o fallback.
- O servidor não deve colocar modelo no APK nem expor chave de serviço ao cliente.

## Hospedagem recomendada

Para a primeira implantação, usar **um RunPod Pod em Secure Cloud com GPU** para o
provedor Kokoro escolhido como principal, mantendo o serviço aquecido. Essa é a
opção inicial recomendada porque a API HTTP já funciona em um processo persistente e
a experiência de conversa se beneficia de baixa latência e ausência de cold start.
O Pod será cobrado enquanto estiver ligado, inclusive ocioso.

O Pod deve:

- Executar a imagem de produção fixada por digest, nunca depender de `latest` sem
  controle de versão.
- Expor somente a porta necessária e aceitar tráfego apenas por uma entrada HTTPS
  protegida. A porta da aplicação não deve ficar aberta sem autenticação.
- Manter o modelo aquecido, limitar concorrência e memória, reiniciar com política
  controlada e publicar health check.
- Usar disco suficiente para imagem, modelo, logs operacionais e atualizações; não
  armazenar áudio ou texto de usuários sem necessidade.
- Começar com um único worker. Escolher o tipo exato de GPU depois de medir a
  latência e verificar preço e disponibilidade atuais.

Serverless pode ser reavaliado se o tráfego for muito irregular e o custo ocioso do
Pod for alto. Scale-to-zero pode adicionar cold start; para voz em conversação, a
decisão deve ser tomada após um teste real. Um endpoint load-balanced exige
confirmar o health check e o contrato HTTP do FastAPI antes de escolhê-lo.

Se as duas opções Kokoro forem exibidas aos usuários, ambas precisam ter um destino
de produção saudável. Não presumir que um Pod atende os dois serviços: antes de
oferecer ambos, decidir entre Pods separados ou uma implantação conjunta validada,
medir consumo de memória e concorrência, e aprovar o custo correspondente.

## Plano de execução

### Fase 1 — fechar requisitos e contratos

- Confirmar as três opções, rótulos e padrão.
- Definir lista de vozes e idiomas suportados por cada serviço.
- Definir orçamento, concorrência de pico e metas de latência.
- Documentar respostas aceitas, formato de áudio, timeout e fallback.
- Confirmar licenças do modelo, imagem e dependências usadas na implantação.

### Fase 2 — adaptar a aplicação

- Expandir `TtsVoiceMode` e a preferência web para representar os dois provedores
  Kokoro e a voz do sistema.
- Migrar valores persistidos antigos (`KOKORO` / `kokoro`) sem perder a preferência
  dos usuários. A regra de migração depende da decisão sobre o padrão.
- Atualizar Android Settings e o seletor web com os três rótulos aprovados.
- Encaminhar todos os botões de ouvir, reprodução de conteúdo e conversa contínua
  pelo mesmo modo selecionado.
- Atualizar `/api/tts` para mapear cada provedor a uma configuração de servidor
  própria, validar entradas e falhar claramente quando a configuração estiver
  ausente.
- Fazer o cliente Android tratar MP3 e WAV pelo tipo real de mídia.
- Preservar barge-in, cancelamento de requisições, mensagens de erro e fallbacks.

### Fase 3 — proteger e preparar infraestrutura

- Provisionar a instância somente após aprovação do orçamento e SKU.
- Implantar o serviço por imagem versionada e digest imutável; manter configuração
  e segredos fora do Git.
- Configurar HTTPS, autenticação entre `/api/tts` e o serviço, health check e
  limites de requisições e concorrência.
- Exigir autenticação/limites adequados na rota do app para evitar abuso e custos
  inesperados. Não confiar apenas em controles da interface.
- Configurar na Vercel, em ambiente Preview primeiro, as URLs dos provedores,
  modelo e chaves necessárias. Configurar `CHISPA_TTS_URL` no build Android para
  apontar ao endpoint publicado do Chispa.
- Não usar `localhost` ou `127.0.0.1` em configuração de produção.

### Fase 4 — validar em staging

- Fazer teste real de geração para cada voz e idioma que será anunciado.
- Verificar status HTTP, formato e decodificação do áudio na web e no Android.
- Confirmar seleção e persistência de cada modo após reiniciar o app.
- Testar todos os botões de ouvir e a conversa contínua.
- Testar barge-in durante geração e reprodução, texto vazio, texto no limite,
  timeout, serviço fora do ar, rede offline e resposta de áudio corrompida.
- Confirmar que os fallbacks usam Web Speech API/Android TTS e que a preferência
  continua a mesma depois do fallback.
- Fazer teste de carga concorrente e medir latência P50/P95, memória, CPU/GPU,
  erros e custo; reduzir limites se a instância saturar.
- Não passar à produção se houver resposta vazia, incompatibilidade de áudio,
  fallback que interrompa o Modo Conversa ou erros sem diagnóstico.

### Fase 5 — publicação gradual e operação

- Implantar primeiro em Preview/staging e testar com aparelhos Android reais e
  navegadores suportados.
- Publicar o serviço e a configuração de produção somente após a aprovação da
  validação.
- Liberar a opção inicialmente para um grupo pequeno; observar métricas e feedback
  antes da liberação geral.
- Monitorar disponibilidade, erros por provedor, latência, saturação e custo. Não
  registrar texto, credenciais ou áudio dos usuários.
- Manter rollback simples: desabilitar o provedor problemático ou apontar a rota
  para o provedor estável, mantendo Voz do sistema disponível.
- Versionar imagem/configuração e manter um procedimento para retornar à versão
  anterior sem apagar dados ou estado do serviço.

## Critérios de aceite para produção

- O seletor apresenta exatamente as opções aprovadas e mantém a escolha entre
  reinicializações.
- Cada opção Kokoro gera áudio válido em todos os fluxos suportados; Voz do sistema
  funciona sem rede.
- Erros e indisponibilidade de qualquer Kokoro acionam fallback sem travar a
  interface nem quebrar barge-in ou conversa contínua.
- Nenhum segredo ou endpoint interno fica exposto no APK ou no JavaScript entregue
  ao navegador.
- A rota rejeita entrada inválida, limita o texto, protege o serviço contra abuso e
  não aceita URLs de provedores fornecidas pelo cliente.
- O serviço tem HTTPS, autenticação, health check, limites de capacidade,
  monitoramento e rollback testado.
- Latência, concorrência e custo atendem aos limites aprovados antes do lançamento.
- README, variáveis de ambiente e instruções operacionais descrevem a configuração
  realmente implantada.

## Fora do escopo deste plano

- Provisionar ou iniciar infraestrutura paga.
- Publicar uma imagem de container, modificar configurações da Vercel ou fazer
  deploy de produção.
- Remover a infraestrutura Kokoro existente ou incluir qualquer modelo no APK.
