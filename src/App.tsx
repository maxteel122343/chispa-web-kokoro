import { useState } from 'react'
import {
  Gamepad2,
  GraduationCap,
  Layers,
  MessageSquare,
  Mic,
} from 'lucide-react'
import { ROAST_INTENSITIES, type AppRoute } from './data/models'
import { useChispaStore } from './state/useChispaStore'
import { OnboardingScreen } from './screens/OnboardingScreen'
import { VoiceHomeScreen } from './screens/VoiceHomeScreen'
import { ChatScreen } from './screens/ChatScreen'
import { GamesScreen } from './screens/GamesScreen'
import { StudyScreen } from './screens/StudyScreen'
import { FlashcardsScreen } from './screens/FlashcardsScreen'
import { GrammarPracticeScreen } from './screens/GrammarPracticeScreen'
import { ProgressScreen } from './screens/ProgressScreen'
import { SettingsScreen } from './screens/SettingsScreen'
import { AuthScreen } from './screens/AuthScreen'

const PRIMARY_TABS: Array<{ id: AppRoute; label: string; icon: typeof Mic }> = [
  { id: 'speak', label: 'Speak', icon: Mic },
  { id: 'chat', label: 'Chat', icon: MessageSquare },
  { id: 'games', label: 'Games', icon: Gamepad2 },
  { id: 'study', label: 'Study', icon: GraduationCap },
  { id: 'cards', label: 'Cards', icon: Layers },
]

export function App() {
  const store = useChispaStore()
  const [route, setRoute] = useState<AppRoute>('speak')
  const [previousRoute, setPreviousRoute] = useState<AppRoute>('speak')

  const navigate = (next: AppRoute) => {
    if (next !== route) {
      setPreviousRoute(route)
      setRoute(next)
    }
  }

  if (!store.preferences.onboardingCompleted) {
    return (
      <OnboardingScreen
        onComplete={(targetCode, level, intensity, nativeCode) => {
          store.completeOnboarding(targetCode, level, intensity, nativeCode)
          setRoute('speak')
        }}
      />
    )
  }

  const hideChrome =
    route === 'settings' || route === 'auth' || route === 'grammar' || route === 'progress'

  const cycleRoast = () => {
    const idx = ROAST_INTENSITIES.findIndex((r) => r.id === store.preferences.roastIntensity)
    const next = ROAST_INTENSITIES[(idx + 1) % ROAST_INTENSITIES.length]
    store.setRoastIntensity(next.id)
  }

  return (
    <div className="min-h-screen bg-[#F8F4EB] text-[#18181B] flex flex-col md:flex-row">
      {/* Desktop Navigation Rail */}
      {!hideChrome && (
        <aside className="hidden md:flex md:w-[92px] lg:w-[210px] shrink-0 flex-col border-r border-[#E7DFD1] bg-[#FFFFFF] px-3 py-5 sticky top-0 h-screen">
          <button
            type="button"
            onClick={() => navigate('speak')}
            className="flex items-center gap-2.5 px-2 mb-7 text-left"
          >
            <img
              src="/images/ic_chispa_icon.jpg"
              alt="Chispa logo"
              referrerPolicy="no-referrer"
              className="h-9 w-9 rounded-xl object-cover shrink-0"
            />
            <span className="hidden lg:block font-display text-xl font-bold tracking-tight text-[#18181B]">
              Chispa
            </span>
          </button>

          <nav className="flex flex-col gap-1.5" aria-label="Main navigation">
            {PRIMARY_TABS.map((tab) => {
              const Icon = tab.icon
              const active = route === tab.id
              return (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => navigate(tab.id)}
                  className={`flex flex-col lg:flex-row items-center gap-1 lg:gap-3 rounded-xl px-2.5 lg:px-3.5 py-2.5 text-xs lg:text-sm font-semibold transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-[#FFEDE0] text-[#EA580C]'
                      : 'text-[#78716C] hover:bg-[#F8F4EB] hover:text-[#18181B]'
                  }`}
                >
                  <Icon className="h-5 w-5 shrink-0" />
                  <span>{tab.label}</span>
                </button>
              )
            })}
          </nav>
        </aside>
      )}

      {/* Main Content */}
      <main className={`flex-1 min-w-0 ${!hideChrome ? 'pb-20 md:pb-6' : 'pb-6'}`}>
        {route === 'speak' && (
          <VoiceHomeScreen
            activeLanguage={store.activeLanguage}
            userLanguages={store.languages}
            preferences={store.preferences}
            voiceState={store.voiceState}
            liveAiEnabled={store.liveAiEnabled}
            onStartListening={() => void store.startVoiceListening()}
            onStopListeningAndSubmit={store.stopVoiceListeningAndSubmit}
            onSubmitText={(t) => void store.submitVoiceUtterance(t)}
            onInterrupt={store.interruptSpeaking}
            onEndConversation={store.endConversationSession}
            onToggleConversationMode={store.setConversationMode}
            onReplayLastReply={() => {
              if (store.voiceState.lastReply?.spokenText) {
                store.speakText(store.voiceState.lastReply.spokenText)
              }
            }}
            onClearError={store.clearVoiceError}
            onCycleRoast={cycleRoast}
            onSwitchLanguage={store.switchOrAddLanguage}
            onSavePhrase={store.savePhraseToFlashcards}
            onExitSituation={store.exitSituationRoleplay}
            onExitGrammar={store.exitGrammarVoicePractice}
            onOpenProgress={() => navigate('progress')}
            onOpenSettings={() => navigate('settings')}
          />
        )}

        {route === 'chat' && (
          <ChatScreen
            activeLanguage={store.activeLanguage}
            conversations={store.conversations}
            selectedChatId={store.selectedChatId}
            messages={store.activeChatMessages}
            isSending={store.isChatSending}
            liveAiEnabled={store.liveAiEnabled}
            onSelectConversation={store.selectConversation}
            onNewChat={store.startNewChat}
            onDeleteConversation={store.deleteConversation}
            onSendMessage={(t) => void store.sendChatMessage(t)}
            onSpeakText={(t) => store.speakText(t)}
            onSavePhrase={store.savePhraseToFlashcards}
          />
        )}

        {route === 'games' && (
          <GamesScreen
            activeLanguage={store.activeLanguage}
            gameSessions={store.gameSessions}
            onCompleteGame={store.recordGameCompletion}
            onSpeakText={(t) => store.speakText(t)}
          />
        )}

        {route === 'study' && (
          <StudyScreen
            activeLanguage={store.activeLanguage}
            lessons={store.lessons}
            situationHistory={store.situationHistory}
            onToggleLesson={store.toggleLessonCompleted}
            onStartSituation={(sit) => {
              store.startSituationRoleplay(sit)
              navigate('speak')
            }}
            onCompletePlacement={store.completePlacementTest}
            onOpenGrammar={() => navigate('grammar')}
            onOpenProgress={() => navigate('progress')}
          />
        )}

        {route === 'cards' && (
          <FlashcardsScreen
            activeLanguage={store.activeLanguage}
            dueCards={store.dueFlashcards}
            allCards={store.flashcards}
            onReviewCard={store.reviewCard}
            onAddCard={store.addFlashcard}
            onGenerateCards={store.generateFlashcards}
            onToggleSuspend={store.toggleCardSuspended}
            onDeleteCard={store.deleteFlashcard}
            onSpeakText={(t) => store.speakText(t)}
          />
        )}

        {route === 'grammar' && (
          <GrammarPracticeScreen
            activeLanguage={store.activeLanguage}
            grammarTopics={store.grammarTopics}
            grammarSessions={store.grammarSessions}
            phrasebookEntries={store.phrasebookEntries}
            onBack={() => navigate('study')}
            onRecordPractice={store.recordGrammarPractice}
            onContinueInVoice={(ctx) => {
              store.startGrammarVoicePractice(ctx)
              navigate('speak')
            }}
            onAddPhrase={store.addPhrasebookEntry}
            onDeletePhrase={store.deletePhrasebookEntry}
            onSpeakText={(t) => store.speakText(t)}
          />
        )}

        {route === 'progress' && (
          <ProgressScreen
            activeLanguage={store.activeLanguage}
            lessons={store.lessons}
            conversations={store.conversations}
            gameSessions={store.gameSessions}
            grammarTopics={store.grammarTopics}
            grammarSessions={store.grammarSessions}
            situationHistory={store.situationHistory}
            memories={store.memories}
            onBack={() => navigate(previousRoute === 'progress' ? 'speak' : previousRoute)}
          />
        )}

        {route === 'settings' && (
          <SettingsScreen
            activeLanguage={store.activeLanguage}
            userLanguages={store.languages}
            preferences={store.preferences}
            kokoroVoices={store.kokoroVoices}
            isLoadingKokoroVoices={store.isLoadingKokoroVoices}
            kokoroVoicesError={store.kokoroVoicesError}
            memories={store.memories}
            authState={store.authState}
            isSyncing={store.isSyncing}
            isLiveAiEnabled={store.liveAiEnabled}
            onBack={() => navigate('speak')}
            onOpenAuth={() => {
              store.clearAuthMessages()
              navigate('auth')
            }}
            onSyncNow={() => void store.syncWithCloud()}
            onSignOut={() => void store.signOut()}
            onSwitchOrAddLanguage={store.switchOrAddLanguage}
            onSetNativeLanguage={store.setNativeLanguage}
            onSetRoastIntensity={store.setRoastIntensity}
            onSetAutoSpeak={store.setAutoSpeak}
            onSetTtsVoiceMode={store.setTtsVoiceMode}
            onSetKokoroVoiceId={store.setKokoroVoiceId}
            onLoadKokoroVoices={() => void store.loadKokoroVoices(false)}
            onRetryLoadKokoroVoices={() => void store.loadKokoroVoices(true)}
            onAddMemory={store.addMemory}
            onDeleteMemory={store.deleteMemory}
          />
        )}

        {route === 'auth' && (
          <AuthScreen
            authState={store.authState}
            isBusy={store.isAuthBusy}
            errorMessage={store.authError}
            infoMessage={store.authInfo}
            onSignIn={(e, p) => void store.signIn(e, p, () => navigate('settings'))}
            onSignUp={(e, p) => void store.signUp(e, p, () => navigate('settings'))}
            onClearMessages={store.clearAuthMessages}
            onContinueOffline={() => navigate('settings')}
          />
        )}
      </main>

      {/* Mobile Bottom Navigation Bar */}
      {!hideChrome && (
        <nav
          aria-label="Mobile navigation"
          className="md:hidden fixed bottom-0 inset-x-0 z-40 grid grid-cols-5 border-t border-[#E7DFD1] bg-[#FFFFFF] px-1 py-1.5"
        >
          {PRIMARY_TABS.map((tab) => {
            const Icon = tab.icon
            const active = route === tab.id
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => navigate(tab.id)}
                className={`flex flex-col items-center justify-center gap-0.5 rounded-xl py-1.5 text-[11px] font-semibold transition-colors ${
                  active ? 'bg-[#FFEDE0] text-[#EA580C]' : 'text-[#78716C]'
                }`}
              >
                <Icon className="h-4.5 w-4.5" />
                <span>{tab.label}</span>
              </button>
            )
          })}
        </nav>
      )}

      {/* Status Toast / Snackbar */}
      {store.statusBanner && (
        <div
          role="status"
          className="fixed bottom-20 md:bottom-6 left-1/2 -translate-x-1/2 z-50 rounded-xl bg-[#18181B] px-4 py-2.5 text-xs font-medium text-white shadow-lg max-w-[90vw] truncate"
        >
          {store.statusBanner}
        </div>
      )}
    </div>
  )
}
export default App
