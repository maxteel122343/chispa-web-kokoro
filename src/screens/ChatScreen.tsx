import { useEffect, useRef, useState } from 'react'
import { BookmarkPlus, MessageSquarePlus, Send, Trash2, Volume2 } from 'lucide-react'
import {
  getTargetLanguage,
  type ConversationEntity,
  type MessageEntity,
  type UserLanguageEntity,
} from '../data/models'
import { PageContainer, SampleNoticeBanner } from '../components/Common'

export function ChatScreen({
  activeLanguage,
  conversations,
  selectedChatId,
  messages,
  isSending,
  liveAiEnabled,
  onSelectConversation,
  onNewChat,
  onDeleteConversation,
  onSendMessage,
  onSpeakText,
  onSavePhrase,
}: {
  activeLanguage: UserLanguageEntity
  conversations: ConversationEntity[]
  selectedChatId: number | null
  messages: MessageEntity[]
  isSending: boolean
  liveAiEnabled: boolean
  onSelectConversation: (id: number) => void
  onNewChat: () => void
  onDeleteConversation: (id: number) => void
  onSendMessage: (text: string) => void
  onSpeakText: (text: string) => void
  onSavePhrase: (phrase: string) => void
}) {
  const [draft, setDraft] = useState('')
  const bottomRef = useRef<HTMLDivElement | null>(null)
  const targetMeta = getTargetLanguage(activeLanguage.code)

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages.length, isSending])

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    const clean = draft.trim()
    if (!clean || isSending) return
    onSendMessage(clean)
    setDraft('')
  }

  return (
    <PageContainer wide>
      <div className="flex items-center justify-between gap-3 mb-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-[#18181B]">Chat</h1>
          <p className="text-xs text-[#78716C]">
            {targetMeta.flagEmoji} {targetMeta.name} · CEFR {activeLanguage.cefrLevel}
          </p>
        </div>
        <button
          type="button"
          onClick={onNewChat}
          className="flex items-center gap-1.5 rounded-xl bg-[#FF6A1A] px-3.5 py-2 text-xs font-semibold text-white hover:bg-[#EA580C] transition-colors whitespace-nowrap"
        >
          <MessageSquarePlus className="h-4 w-4" />
          New chat
        </button>
      </div>

      {!liveAiEnabled && (
        <div className="mb-4">
          <SampleNoticeBanner />
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-[240px_1fr] gap-4 items-start">
        {/* Conversation List */}
        <aside className="rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] p-2.5 max-h-[220px] lg:max-h-[600px] overflow-y-auto">
          {conversations.length === 0 ? (
            <p className="p-3 text-xs text-[#78716C] text-center">
              Start a roast session by typing a message.
            </p>
          ) : (
            <div className="space-y-1">
              {conversations.map((conv) => {
                const selected = conv.id === selectedChatId
                return (
                  <div
                    key={conv.id}
                    className={`group flex items-center justify-between gap-1 rounded-xl px-3 py-2 transition-colors ${
                      selected
                        ? 'bg-[#FFEDE0] text-[#EA580C]'
                        : 'hover:bg-[#F8F4EB] text-[#18181B]'
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => onSelectConversation(conv.id)}
                      className="min-w-0 flex-1 text-left"
                    >
                      <div className="truncate text-xs font-semibold">{conv.title}</div>
                      <div className="text-[11px] text-[#78716C]">
                        {conv.source === 'voice' ? 'Voice' : 'Text'}
                      </div>
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteConversation(conv.id)}
                      aria-label="Delete conversation"
                      className="rounded-lg p-1 text-[#78716C] opacity-70 hover:opacity-100 hover:bg-white/70 hover:text-[#DC2626]"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                )
              })}
            </div>
          )}
        </aside>

        {/* Thread View */}
        <section className="flex flex-col rounded-2xl border border-[#E7DFD1] bg-[#FFFFFF] min-h-[460px] max-h-[68vh]">
          <div className="flex-1 overflow-y-auto p-4 sm:p-5 space-y-4">
            {messages.length === 0 ? (
              <div className="flex h-full min-h-[260px] flex-col items-center justify-center text-center px-4">
                <img
                  src="/images/img_chispa_mascot.jpg"
                  alt="Chispa tutor"
                  referrerPolicy="no-referrer"
                  className="h-20 w-20 rounded-full object-cover mascot-blend mb-3"
                />
                <h2 className="font-display text-lg font-semibold text-[#18181B]">
                  Start a roast session
                </h2>
                <p className="mt-1 max-w-sm text-xs text-[#52525B]">
                  Send a sentence in {targetMeta.name} and Chispa replies with Correction, Roast, and your Next Challenge.
                </p>
              </div>
            ) : (
              messages.map((msg) => {
                if (msg.role === 'user') {
                  return (
                    <div key={msg.id} className="flex justify-end">
                      <div className="max-w-[85%] rounded-2xl rounded-br-md bg-[#18181B] px-4 py-2.5 text-sm text-white">
                        {msg.content}
                      </div>
                    </div>
                  )
                }

                return (
                  <div key={msg.id} className="flex flex-col items-start gap-1.5">
                    <div className="w-full max-w-[92%] rounded-2xl rounded-bl-md border border-[#E7DFD1] bg-[#F8F4EB]/70 p-4 space-y-2.5">
                      {msg.correction && (
                        <div>
                          <div className="font-mono text-[10px] font-semibold text-[#15803D]">
                            CORREÇÃO
                          </div>
                          <p className="text-sm text-[#18181B] mt-0.5 leading-relaxed">
                            {msg.correction}
                          </p>
                        </div>
                      )}
                      {msg.roast && (
                        <div>
                          <div className="font-mono text-[10px] font-semibold text-[#EA580C]">
                            ROAST
                          </div>
                          <p className="text-sm text-[#18181B] mt-0.5 leading-relaxed">
                            {msg.roast}
                          </p>
                        </div>
                      )}
                      {msg.nextChallenge && (
                        <div>
                          <div className="font-mono text-[10px] font-semibold text-[#1D4ED8]">
                            DESAFIO
                          </div>
                          <p className="text-sm text-[#18181B] mt-0.5 leading-relaxed">
                            {msg.nextChallenge}
                          </p>
                        </div>
                      )}
                      {!msg.correction && !msg.roast && !msg.nextChallenge && (
                        <p className="text-sm text-[#18181B]">{msg.content}</p>
                      )}

                      <div className="flex items-center gap-2 pt-1.5 border-t border-[#E7DFD1]">
                        <button
                          type="button"
                          onClick={() => onSpeakText(msg.content)}
                          className="flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-medium text-[#52525B] hover:bg-white hover:text-[#18181B]"
                        >
                          <Volume2 className="h-3.5 w-3.5" />
                          Read aloud
                        </button>
                        <button
                          type="button"
                          onClick={() => onSavePhrase(msg.correction || msg.content)}
                          className="flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-medium text-[#52525B] hover:bg-white hover:text-[#18181B]"
                        >
                          <BookmarkPlus className="h-3.5 w-3.5" />
                          Save to flashcards
                        </button>
                      </div>
                    </div>
                  </div>
                )
              })
            )}
            {isSending && (
              <div className="text-xs font-mono text-[#78716C]">Cooking a roast…</div>
            )}
            <div ref={bottomRef} />
          </div>

          <form
            onSubmit={handleSubmit}
            className="flex items-center gap-2 border-t border-[#E7DFD1] p-3"
          >
            <input
              type="text"
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
              placeholder={`Write something in ${targetMeta.name}…`}
              className="flex-1 rounded-xl border border-[#D6CCBB] bg-[#F8F4EB]/50 px-3.5 py-2.5 text-sm text-[#18181B] focus:border-[#FF6A1A] focus:outline-none"
            />
            <button
              type="submit"
              disabled={!draft.trim() || isSending}
              aria-label="Send message"
              className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#FF6A1A] text-white hover:bg-[#EA580C] disabled:opacity-50 transition-colors"
            >
              <Send className="h-4 w-4" />
            </button>
          </form>
        </section>
      </div>
    </PageContainer>
  )
}
