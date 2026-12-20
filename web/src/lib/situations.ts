export interface StudySituation {
  id: string
  category: 'daily_life' | 'travel' | 'shopping_services' | 'social' | 'work'
  title: string
  objective: string
  role: string
}

export const SITUATION_CATEGORIES = [
  ['all', 'Todas'],
  ['daily_life', 'Vida diária'],
  ['travel', 'Viagem'],
  ['shopping_services', 'Compras e serviços'],
  ['social', 'Social'],
  ['work', 'Trabalho'],
] as const

export const STUDY_SITUATIONS: StudySituation[] = [
  { id: 'medical_appointment', category: 'daily_life', title: 'Marcar consulta médica', objective: 'Ligar para uma clínica e marcar uma consulta.', role: 'Recepcionista oferecendo horários.' },
  { id: 'neighbour_problem', category: 'daily_life', title: 'Problema com o vizinho', objective: 'Conversar sobre ruído repetido à noite.', role: 'Vizinho com sua própria rotina.' },
  { id: 'flat_viewing', category: 'daily_life', title: 'Ver um apartamento', objective: 'Visitar um apartamento que você pode alugar.', role: 'Corretor respondendo perguntas.' },
  { id: 'school_meeting', category: 'daily_life', title: 'Reunião da escola', objective: 'Conversar sobre o progresso de uma criança.', role: 'Professor discutindo progresso.' },
  { id: 'household_repair', category: 'daily_life', title: 'Arrumar algo em casa', objective: 'Agendar ajuda para um eletrodoméstico quebrado.', role: 'Técnico verificando horários.' },
  { id: 'recount_day', category: 'daily_life', title: 'Contar seu dia', objective: 'Conversar com um amigo no fim do dia.', role: 'Amigo ouvindo e compartilhando.' },
  { id: 'weather_chat', category: 'daily_life', title: 'Conversar sobre o tempo', objective: 'Falar sobre o clima de hoje.', role: 'Vizinho amigável.' },
  { id: 'daily_routine', category: 'daily_life', title: 'Rotina diária', objective: 'Descrever uma rotina normal de semana.', role: 'Conhecido comparando rotinas.' },
  { id: 'household_chores', category: 'daily_life', title: 'Dividir tarefas', objective: 'Dividir tarefas com alguém que mora com você.', role: 'Colega cooperativo.' },
  { id: 'plan_dinner', category: 'daily_life', title: 'Planejar o jantar', objective: 'Decidir o que cozinhar com ingredientes disponíveis.', role: 'Colega discutindo ingredientes.' },
  { id: 'change_reservation', category: 'travel', title: 'Alterar reserva', objective: 'Mudar a data de uma reserva de viagem.', role: 'Atendente verificando opções.' },
  { id: 'hotel_problem', category: 'travel', title: 'Problema no hotel', objective: 'Relatar um problema no quarto.', role: 'Recepcionista oferecendo solução.' },
  { id: 'ask_directions', category: 'travel', title: 'Perguntar o caminho', objective: 'Encontrar um destino em uma cidade nova.', role: 'Morador usando pontos de referência.' },
  { id: 'missed_connection', category: 'travel', title: 'Perder uma conexão', objective: 'Explicar um atraso e encontrar o próximo percurso.', role: 'Agente de transporte.' },
  { id: 'lost_luggage', category: 'travel', title: 'Bagagem perdida', objective: 'Relatar uma mala que não chegou.', role: 'Agente de bagagens.' },
  { id: 'buy_ticket', category: 'travel', title: 'Comprar passagem', objective: 'Comprar uma passagem na estação.', role: 'Atendente de bilhete.' },
  { id: 'hotel_check_in', category: 'travel', title: 'Check-in no hotel', objective: 'Confirmar uma reserva e perguntar sobre café da manhã.', role: 'Recepcionista acolhedora.' },
  { id: 'taxi_ride', category: 'travel', title: 'Chamar táxi', objective: 'Pedir uma corrida curta.', role: 'Despachante de táxi.' },
  { id: 'collect_key', category: 'travel', title: 'Buscar chave', objective: 'Encontrar o anfitrião para receber uma chave.', role: 'Anfitrião amigável.' },
  { id: 'local_recommendations', category: 'travel', title: 'Perguntar recomendações', objective: 'Pedir sugestões locais de passeio.', role: 'Morador local.' },
  { id: 'return_purchase', category: 'shopping_services', title: 'Devolver compra', objective: 'Devolver um produto com defeito ou inadequado.', role: 'Assistente da loja.' },
  { id: 'restaurant_order', category: 'shopping_services', title: 'Pedir em restaurante', objective: 'Escolher prato e explicar preferência.', role: 'Garçom verificando ingredientes.' },
  { id: 'phone_contract', category: 'shopping_services', title: 'Escolher plano de celular', objective: 'Comparar dois planos de dados.', role: 'Consultor da loja.' },
  { id: 'bank_appointment', category: 'shopping_services', title: 'Consulta no banco', objective: 'Perguntar sobre abrir uma conta.', role: 'Funcionário do banco.' },
  { id: 'delivery_problem', category: 'shopping_services', title: 'Problema na entrega', objective: 'Contatar suporte sobre um pacote ausente.', role: 'Atendente de suporte.' },
  { id: 'bakery_purchase', category: 'shopping_services', title: 'Comprar na padaria', objective: 'Comprar pão e itens de café da manhã.', role: 'Atendente da padaria.' },
  { id: 'clothes_shopping', category: 'shopping_services', title: 'Comprar roupas', objective: 'Encontrar um item no tamanho correto.', role: 'Assistente da loja.' },
  { id: 'cafe_order', category: 'shopping_services', title: 'Pedir em café', objective: 'Pedir café e um lanche.', role: 'Barista.' },
  { id: 'haircut_appointment', category: 'shopping_services', title: 'Marcar corte de cabelo', objective: 'Explicar como quer cortar o cabelo.', role: 'Cabeleireiro.' },
  { id: 'supermarket_help', category: 'shopping_services', title: 'Ajuda no supermercado', objective: 'Encontrar itens em uma seção desconhecida.', role: 'Funcionário do supermercado.' },
  { id: 'meet_someone', category: 'social', title: 'Conhecer alguém', objective: 'Se apresentar em uma reunião.', role: 'Convidado amigável.' },
  { id: 'make_plans', category: 'social', title: 'Marcar encontro', objective: 'Negociar horário e lugar com amigo.', role: 'Amigo com semana movimentada.' },
  { id: 'decline_invitation', category: 'social', title: 'Recusar convite', objective: 'Recusar um convite com educação.', role: 'Amigo convidando.' },
  { id: 'resolve_misunderstanding', category: 'social', title: 'Resolver mal-entendido', objective: 'Clarificar uma mensagem confusa.', role: 'Amigo aberto a esclarecer.' },
  { id: 'host_visitors', category: 'social', title: 'Receber visitas', objective: 'Acolher amigos que ficam em casa.', role: 'Amigo visitante.' },
  { id: 'congratulate_friend', category: 'social', title: 'Parabenizar amigo', objective: 'Celebrar uma boa notícia.', role: 'Amigo feliz.' },
  { id: 'hobbies_chat', category: 'social', title: 'Conversar sobre hobbies', objective: 'Explicar o que gosta de fazer.', role: 'Amigo curioso.' },
  { id: 'family_chat', category: 'social', title: 'Conversar sobre família', objective: 'Contar histórias familiares.', role: 'Conhecido amigável.' },
  { id: 'invite_friend', category: 'social', title: 'Convidar amigo', objective: 'Convidar alguém para comer ou sair.', role: 'Amigo respondendo.' },
  { id: 'choose_gift', category: 'social', title: 'Escolher presente', objective: 'Escolher um presente juntos.', role: 'Amigo fazendo compras.' },
  { id: 'introduce_yourself', category: 'work', title: 'Se apresentar no trabalho', objective: 'Conhecer um colega no primeiro dia.', role: 'Colega acolhedor.' },
  { id: 'explain_task', category: 'work', title: 'Explicar uma tarefa', objective: 'Ensinar uma tarefa comum ao colega.', role: 'Colega aprendendo os passos.' },
  { id: 'clarify_instructions', category: 'work', title: 'Clarificar instruções', objective: 'Perguntar sobre um detalhe ambíguo.', role: 'Gestor esclarecendo o escopo.' },
  { id: 'negotiate_deadline', category: 'work', title: 'Negociar prazo', objective: 'Pedir uma extensão realista.', role: 'Gerente de projeto.' },
  { id: 'share_proposal', category: 'work', title: 'Apresentar proposta', objective: 'Sugerir uma melhoria no fluxo de trabalho.', role: 'Colega com preocupação.' },
  { id: 'late_arrival', category: 'work', title: 'Avisar atraso', objective: 'Informar um pequeno atraso.', role: 'Colega compreensivo.' },
  { id: 'work_update', category: 'work', title: 'Atualização de trabalho', objective: 'Compartilhar progresso rápido.', role: 'Colega interessado.' },
  { id: 'arrange_meeting', category: 'work', title: 'Agendar reunião', objective: 'Encontrar um horário para os dois.', role: 'Colega verificando agenda.' },
  { id: 'colleague_help', category: 'work', title: 'Pedir ajuda ao colega', objective: 'Pedir ajuda em uma tarefa simples.', role: 'Colega prestativo.' },
  { id: 'break_chat', category: 'work', title: 'Conversar no intervalo', objective: 'Fazer conversa leve no café.', role: 'Colega amigável.' },
]
