# Plano de produção: vozes Kokoro no Chispa

## Objetivo

Usar Kokoro-FastAPI como a voz padrão do Chispa na web e no Android, mantendo a voz
do sistema como escolha manual para uso offline. Uma falha do Kokoro-FastAPI deve
ser apresentada ao usuário e nunca deve trocar automaticamente para outra voz.

## Estado conhecido

- Android e web oferecem Kokoro-FastAPI e Voz do sistema. Preferências antigas
  (`KOKORO` e `kokoro`) migram para Kokoro-FastAPI.
- Uma falha de síntese ou reprodução mostra um erro; não aciona automaticamente
  Android TextToSpeech nem Web Speech API. A voz do sistema continua selecionável.
- Android e web carregam o catálogo de vozes do Kokoro pelo proxy server-side
  `/api/tts`. O catálogo é dinâmico: a lista base do modelo contém 54 vozes, e o
  Space atual retornou 72 entradas instaladas em 8 idiomas. O usuário pode escolher
  qualquer uma e a preferência é salva separadamente por idioma de estudo.
- `pf_dora` é a voz recomendada para português brasileiro e também a recomendação
  para `pt-PT`, pois as vozes portuguesas disponíveis têm pronúncia brasileira.
  Idiomas sem uma voz Kokoro nativa não recebem uma voz inglesa automática.
- A rota web `/api/tts` encaminha somente o provedor `kokoro_fastapi`. Prefere
  `KOKORO_FASTAPI_TTS_ENDPOINT` e mantém `KOKORO_TTS_ENDPOINT` e `KOKORO_TTS_URL`
  como aliases de compatibilidade.
- As respostas do tutor usam SSE do Qwen, limite de 280 tokens e até cinco memórias.
  Android e web exibem texto parcial e enfileiram seções concluídas para síntese
  progressiva; o Android retoma a escuta contínua 180 ms após o áudio terminar.
- O modo contínuo do Android envia após 1.200 ms de silêncio. Barge-in interrompe a
  geração ativa, interrompe a reprodução e evita reproduzir seções enfileiradas.
  Na web, também cancela a requisição de chat ativa.
- O Android chama a URL configurada em `CHISPA_TTS_URL`, normalmente a rota web
  `/api/tts`; não deve chamar diretamente um provedor público.
- O Space Hugging Face `seeker-zone-70/Lindu` usa a imagem oficial
  `ghcr.io/remsky/kokoro-fastapi-cpu:v0.10.0` e expõe
  `https://seeker-zone-70-lindu.hf.space/v1/audio/speech`. Seu hardware atual é
  CPU Basic; pode haver cold start após períodos sem uso.
- O Space `/health` respondeu como saudável e uma requisição sem autenticação foi
  recusada. A rota de síntese da Vercel já foi validada com uma resposta MP3 real.
  A nova lista de vozes e os seletores desta alteração precisam ser implantados
  antes de ficarem disponíveis aos usuários.
- A chave é mantida como Secret no Space e como variável server-only na Vercel. Não
  incluí-la no APK, no browser ou no Git.

## Decisões de produto e operação

Decisões atuais:

- O seletor contém **Kokoro-FastAPI** (padrão) e **Voz do sistema**. Não há um
  terceiro modo Kokoro: não existe um segundo endpoint público distinto.
- O seletor de voz Kokoro lista o catálogo retornado pelo servidor, incluindo
  todas as vozes disponíveis, e persiste uma escolha independente para cada idioma
  de estudo. A voz recomendada é específica ao idioma quando há uma voz nativa.
- Kokoro-FastAPI é uma única opção de serviço, não um segundo modelo ou uma promessa
  de qualidade diferente.
- O Space CPU existente é adequado para integração inicial, mas sua latência e
  disponibilidade precisam ser avaliadas antes de assumir requisitos de produção.

## Arquitetura proposta

### Fluxo da web

1. A web obtém as opções de voz por `GET /api/tts`; o proxy consulta
   `/v1/audio/voices` com a chave mantida no servidor. A síntese envia texto, voz,
   idioma e identificador do provedor para `POST /api/tts`. No modo Voz do sistema,
   usa Web Speech API diretamente, sem chamar a rota.
2. A rota valida texto, voz, idioma e provedor; o endpoint vem de configuração
   server-side e nunca de uma URL arbitrária enviada pelo cliente.
3. A rota encaminha a solicitação ao Kokoro-FastAPI e devolve o áudio com o
   `Content-Type` recebido.
4. A escolha de voz fica salva por idioma neste navegador. Se a chamada ou
   reprodução falhar, a interface mostra um aviso e não chama Web Speech API
   automaticamente. Não registra o texto falado em logs.

### Fluxo do Android

1. DataStore persiste o modo selecionado e o ID da voz por idioma; valores antigos
   `KOKORO` são migrados para `KOKORO_FASTAPI`.
2. Nas configurações, o app carrega as vozes por `GET CHISPA_TTS_URL`; no modo
   Kokoro-FastAPI, envia o ID escolhido ao endpoint HTTPS do Chispa, que encaminha
   ao serviço configurado.
3. O app reproduz o áudio e interrompe geração/reprodução no barge-in. O Modo
   Conversa contínua permanece funcional.
4. Sem rede, com timeout, resposta inválida ou falha de reprodução, o app mostra um
   erro e não inicia `TextToSpeech`. A seleção não muda silenciosamente.
5. A opção Voz do sistema usa `TextToSpeech` diretamente e não faz chamada de rede.

### Contrato comum

- Usar HTTPS entre Vercel e os serviços de TTS.
- Restringir a rota `/api/tts` ao provedor `kokoro_fastapi`. O modo `system` é
  tratado localmente pelos clientes e não chama essa rota.
- Pedir resposta MP3 ao FastAPI e manter o `Content-Type` correto na resposta.
- Manter seleção de voz e idioma explícita, validada e compatível com as vozes
  retornadas pelo catálogo. Recomendar vozes nativas por idioma; não aplicar voz
  inglesa automaticamente a idiomas sem suporte.
- O catálogo pode incluir vozes brasileiras, mas não vozes de português europeu;
  informar essa limitação ao usuário de `pt-PT`.
- O servidor não deve colocar modelo no APK nem expor chave de serviço ao cliente.

## Hospedagem atual

O Kokoro-FastAPI está no Space Hugging Face `seeker-zone-70/Lindu`, usando CPU
Basic. A imagem oficial é fixada em `v0.10.0`, e a API requer autenticação. O Space
pode dormir quando ocioso; a primeira síntese após esse período pode demorar.

Antes de depender deste serviço para conversas em produção, medir cold start,
latência, concorrência e disponibilidade com tráfego real. Se esses limites não
forem aceitáveis, selecionar uma instância persistente ou GPU após comparar custo e
capacidade; não provisionar outra infraestrutura sem aprovação.

## Plano de execução

### Fase 1 — contrato e preferências

- Manter Kokoro-FastAPI como padrão e Voz do sistema como opção manual.
- Preservar a migração de preferências antigas para Kokoro-FastAPI.
- Manter vozes/idiomas explícitos, validação de entrada, MP3 e timeout documentado.
- Não registrar texto, credenciais ou áudio dos usuários.

### Fase 2 — adaptar a aplicação

- Persistir `KOKORO_FASTAPI` ou `SYSTEM` no Android e `kokoro_fastapi` ou `system`
  na web.
- Migrar valores persistidos antigos (`KOKORO` / `kokoro`) para Kokoro-FastAPI.
- Mostrar apenas Kokoro-FastAPI e Voz do sistema no seletor de modo; carregar e
  permitir escolher as vozes retornadas por `/v1/audio/voices`.
- Salvar separadamente a voz escolhida para cada idioma de estudo e definir
  recomendações próprias para os idiomas com voz nativa.
- Encaminhar todos os botões de ouvir, reprodução de conteúdo e conversa contínua
  pelo mesmo modo selecionado.
- Manter streaming do tutor por SSE, resposta parcial visível e TTS progressivo
  por seção, respeitando o cancelamento de barge-in e a retomada do modo contínuo.
- Limitar respostas do tutor a 280 tokens e o contexto de memórias a cinco itens;
  manter o silêncio de envio em 1.200 ms e a retomada do microfone em 180 ms.
- Atualizar `/api/tts` para validar o provedor e encaminhar ao endpoint
  `KOKORO_FASTAPI_TTS_ENDPOINT`.
- Verificar a reprodução do MP3 no cliente Android.
- Preservar barge-in, cancelamento de requisições e mensagens de erro; não executar
  fallback automático para outra voz.

### Fase 3 — proteger e preparar infraestrutura

- Manter a configuração atual do Space e seus segredos fora do Git.
- Configurar HTTPS, autenticação entre `/api/tts` e o serviço, health check e
  limites de requisições e concorrência.
- Exigir autenticação/limites adequados na rota do app para evitar abuso e custos
  inesperados. Não confiar apenas em controles da interface.
- Configurar `KOKORO_FASTAPI_TTS_ENDPOINT`, modelo e chave na Vercel. O antigo
  `KOKORO_TTS_ENDPOINT` continua aceito como alias. Configurar `CHISPA_TTS_URL` no
  build Android para apontar ao endpoint público `/api/tts` do Chispa.
- Não usar `localhost` ou `127.0.0.1` em configuração de produção.

### Fase 4 — validar em staging

- Fazer teste real de geração para cada voz e idioma que será anunciado.
- Confirmar que todas as 54 vozes retornadas pelo Space aparecem nos seletores web
  e Android e que as escolhas são independentes por idioma.
- Confirmar que português usa uma voz brasileira por padrão e que `pt-PT` informa
  sobre a pronúncia brasileira; idiomas sem voz nativa não escolhem inglês
  automaticamente.
- Verificar status HTTP, formato e decodificação do áudio na web e no Android.
- Confirmar seleção e persistência de cada modo após reiniciar o app.
- Testar todos os botões de ouvir e a conversa contínua.
- Testar barge-in durante geração e reprodução, texto vazio, texto no limite,
  timeout, serviço fora do ar, rede offline e resposta de áudio corrompida.
- Confirmar que falhas exibem erro sem acionar outra voz e que a Voz do sistema
  pode ser selecionada manualmente.
- Fazer teste de carga concorrente e medir latência P50/P95, memória, CPU/GPU,
  erros e custo; reduzir limites se a instância saturar.
- Não passar à produção se houver resposta vazia, incompatibilidade de áudio,
  interrupção do Modo Conversa ou erros sem diagnóstico.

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

- O seletor apresenta Kokoro-FastAPI como padrão e Voz do sistema como escolha
  manual; a seleção persiste após reinicializações.
- Kokoro-FastAPI gera áudio válido nos fluxos suportados; Voz do sistema funciona
  sem rede quando a voz está instalada.
- Erros do FastAPI são mostrados sem fallback automático e sem quebrar barge-in ou
  conversa contínua.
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
