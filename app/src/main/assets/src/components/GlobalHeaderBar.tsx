import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowRight,
  Bell,
  Calendar,
  Clock,
  Search,
  Sparkles,
  X,
} from 'lucide-react';
import {
  dateToEthiopian,
  formatDeviceClock12h,
  formatIsoToGregorianDisplay,
  toLocalIsoDate,
} from '../utils/ethiopianCalendar';
import { GlobalSearchDestination, GlobalSearchResultItem } from '../utils/globalSearch';
import { useYtStore } from '../context/YtStoreContext';

interface GlobalHeaderBarProps {
  onNavigateDestination: (dest: GlobalSearchDestination) => void;
}

export function GlobalHeaderBar({ onNavigateDestination }: GlobalHeaderBarProps) {
  const {
    searchGlobal,
    pendingSavingsPrompt,
    confirmSavingsPrompt,
    dismissSavingsPrompt,
    activeDailyAlarm,
    dailyUserName,
    startSmartProgramNow,
    snoozeSmartProgram,
    dismissDailyAlarm,
    resolveDailyEndCheckIn,
    pendingSavingsPlanPrompt,
    confirmSavingsPlanPrompt,
    dismissSavingsPlanPrompt,
    activeZodiacNotifPopup,
    respondZodiacNotification,
    dismissZodiacNotifPopup,
    appPreferences,
  } = useYtStore();

  const [now, setNow] = useState<Date>(() => new Date());
  const [dateDisplayMode, setDateDisplayMode] = useState<'ethiopian' | 'gregorian'>(
    () => appPreferences.defaultCalendar ?? 'ethiopian'
  );
  const [rawQuery, setRawQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [searchFocused, setSearchFocused] = useState(false);
  const searchBoxRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (appPreferences.defaultCalendar) {
      setDateDisplayMode(appPreferences.defaultCalendar);
    }
  }, [appPreferences.defaultCalendar]);

  // Sync device clock every second accurately
  useEffect(() => {
    const id = window.setInterval(() => setNow(new Date()), 1000);
    return () => window.clearInterval(id);
  }, []);

  // Debounce global search 150ms
  useEffect(() => {
    const t = window.setTimeout(() => setDebouncedQuery(rawQuery), 150);
    return () => window.clearTimeout(t);
  }, [rawQuery]);

  // Close search dropdown on outside click
  useEffect(() => {
    const onDocClick = (e: MouseEvent) => {
      if (searchBoxRef.current && !searchBoxRef.current.contains(e.target as Node)) {
        setSearchFocused(false);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, []);

  const clock = useMemo(() => formatDeviceClock12h(now), [now]);
  const ethDate = useMemo(() => dateToEthiopian(now), [now]);
  const gregDisplay = useMemo(() => formatIsoToGregorianDisplay(toLocalIsoDate(now)), [now]);

  const results = useMemo(() => {
    if (!debouncedQuery.trim()) return [];
    return searchGlobal(debouncedQuery);
  }, [debouncedQuery, searchGlobal]);

  const groupedResults = useMemo(() => {
    const map = new Map<string, GlobalSearchResultItem[]>();
    for (const item of results) {
      const list = map.get(item.category) ?? [];
      list.push(item);
      map.set(item.category, list);
    }
    return Array.from(map.entries());
  }, [results]);

  return (
    <>
      <div className="bg-[#151412] border-b border-[#C8AA6E]/30 px-4 md:px-6 py-2">
        <div className="max-w-[1440px] mx-auto flex flex-wrap items-center justify-between gap-3">
          {/* Live Clock + Dual Ethiopian/Gregorian Calendar Strip */}
          <div className="flex flex-wrap items-center gap-2.5 text-xs">
            <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl bg-[#1A1814] border border-[#C8AA6E]/35">
              <Clock className="w-3.5 h-3.5 text-[#C8AA6E]" />
              <span className="font-mono-tabular font-bold text-[#F2E8D5]">{clock.timeText}</span>
              <span className="text-[11px] font-semibold text-[#C8AA6E]">{clock.ampm}</span>
              <span className="text-[#6E675C]">·</span>
              <span className="text-[#E6DEC8] font-medium">
                {clock.weekdayAmharic} ({clock.weekdayEnglish})
              </span>
              <span className="hidden xl:inline text-[10px] text-[#9C9283]">
                · {clock.timezoneLabel}
              </span>
            </div>

            <button
              type="button"
              onClick={() =>
                setDateDisplayMode((m) => (m === 'ethiopian' ? 'gregorian' : 'ethiopian'))
              }
              title="Click to toggle primary Ethiopian / Gregorian calendar focus"
              className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl bg-[#1A1814] hover:bg-[#242018] border border-[#C8AA6E]/35 transition-colors"
            >
              <Calendar className="w-3.5 h-3.5 text-[#C8AA6E]" />
              {dateDisplayMode === 'ethiopian' ? (
                <span className="font-mono-tabular text-[#F2E8D5] font-semibold">
                  Eth: {ethDate.formattedNumeric} ({ethDate.monthNameAmharic})
                  <span className="text-[#9C9283] font-normal ml-2">Greg: {gregDisplay}</span>
                </span>
              ) : (
                <span className="font-mono-tabular text-[#F2E8D5] font-semibold">
                  Greg: {gregDisplay}
                  <span className="text-[#9C9283] font-normal ml-2">
                    Eth: {ethDate.formattedNumeric} ({ethDate.monthNameAmharic})
                  </span>
                </span>
              )}
            </button>
          </div>

          {/* Global Live Debounced Search Bar */}
          <div ref={searchBoxRef} className="relative flex-1 min-w-[230px] max-w-md">
            <div className="relative flex items-center">
              <Search className="w-4 h-4 text-[#C8AA6E] absolute left-3 pointer-events-none" />
              <input
                type="search"
                value={rawQuery}
                onFocus={() => setSearchFocused(true)}
                onChange={(e) => {
                  setRawQuery(e.target.value);
                  setSearchFocused(true);
                }}
                placeholder="Search YT (Survey, ቁጠባ, Recipes, ኮከብ, Bank...)"
                aria-label="Global YT Search"
                className="w-full rounded-xl bg-[#1A1814] border border-[#38332C] focus:border-[#C8AA6E] text-[#F4EDE1] placeholder:text-[#7D7466] pl-9 pr-8 py-1.5 text-xs focus:outline-none min-h-[38px]"
              />
              {rawQuery && (
                <button
                  type="button"
                  onClick={() => {
                    setRawQuery('');
                    setDebouncedQuery('');
                  }}
                  aria-label="Clear search"
                  className="absolute right-2 p-1 text-[#9C9283] hover:text-[#F4EDE1]"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {searchFocused && debouncedQuery.trim().length > 0 && (
              <div className="absolute left-0 right-0 top-[calc(100%+6px)] z-50 rounded-2xl bg-[#1B1A16] border border-[#C8AA6E]/45 shadow-2xl max-h-[70vh] overflow-y-auto yt-scroll p-2 space-y-2">
                {results.length === 0 ? (
                  <div className="p-4 text-center text-xs text-[#9C9283]">
                    No matching sections or records for &ldquo;{debouncedQuery}&rdquo;.
                  </div>
                ) : (
                  groupedResults.map(([category, items]) => (
                    <div key={category} className="space-y-1">
                      <div className="px-2.5 pt-1 text-[10px] font-bold uppercase tracking-wider text-[#C8AA6E]">
                        {category}
                      </div>
                      {items.map((item) => (
                        <button
                          key={item.id}
                          type="button"
                          onClick={() => {
                            onNavigateDestination(item.destination);
                            setSearchFocused(false);
                          }}
                          className="w-full text-left px-3 py-2 rounded-xl hover:bg-[#26231C] flex items-center justify-between gap-2 transition-colors"
                        >
                          <div className="min-w-0">
                            <div className="text-xs font-semibold text-[#F4EDE1] truncate">
                              {item.title}
                            </div>
                            <div className="text-[11px] text-[#9C9283] truncate">
                              {item.subtitle}
                            </div>
                          </div>
                          <ArrowRight className="w-3.5 h-3.5 text-[#C8AA6E] shrink-0" />
                        </button>
                      ))}
                    </div>
                  ))
                )}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Global Interactive Monthly Savings Alarm Confirmation Modal */}
      {pendingSavingsPrompt && (
        <div className="fixed inset-0 z-[95] bg-black/75 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-[#1C1B18] yt-gold-frame rounded-2xl max-w-md w-full p-6 space-y-5 shadow-2xl">
            <div className="flex items-start gap-3">
              <div className="w-11 h-11 rounded-xl bg-[#C8AA6E]/20 border border-[#C8AA6E]/50 text-[#C8AA6E] flex items-center justify-center shrink-0">
                <Bell className="w-5 h-5" />
              </div>
              <div className="space-y-1">
                <div className="text-xs font-mono-tabular text-[#C8AA6E] flex items-center gap-1">
                  <Sparkles className="w-3.5 h-3.5" />
                  <span>ቁጠባ Alarm · {pendingSavingsPrompt.year}-{String(pendingSavingsPrompt.month).padStart(2, '0')}-{String(pendingSavingsPrompt.day).padStart(2, '0')}</span>
                </div>
                <h3 className="text-lg font-bold text-[#F2E8D5]">
                  በዚህ ቀን ቁጠባ አድርገሃል?
                </h3>
                <p className="text-xs text-[#B5AB99]">
                  {pendingSavingsPrompt.schedule.title} · Planned Savings:{' '}
                  <span className="font-mono-tabular font-bold text-[#F2E8D5]">
                    {pendingSavingsPrompt.schedule.amount.toLocaleString()} ብር
                  </span>
                </p>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => confirmSavingsPrompt(true)}
                className="py-3 px-4 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold min-h-[44px]"
              >
                አዎ (Yes — Saved)
              </button>
              <button
                type="button"
                onClick={() => confirmSavingsPrompt(false)}
                className="py-3 px-4 rounded-xl bg-rose-700/80 hover:bg-rose-600 text-white text-xs font-bold min-h-[44px]"
              >
                አልተፈጸመም (No — Missed)
              </button>
            </div>
            <button
              type="button"
              onClick={dismissSavingsPrompt}
              className="w-full py-2 text-xs text-[#9C9283] hover:text-[#F4EDE1]"
            >
              Remind me later
            </button>
          </div>
        </div>
      )}

      {/* Auto Monthly Savings Plan Due Prompt Modal */}
      {pendingSavingsPlanPrompt && (
        <div className="fixed inset-0 z-[96] bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-[#1C1B18] yt-gold-frame rounded-2xl max-w-md w-full p-6 space-y-4 shadow-2xl">
            <div className="space-y-1">
              <div className="text-xs font-mono-tabular text-[#C8AA6E]">
                Auto Plan · {pendingSavingsPlanPrompt.year}-{String(pendingSavingsPlanPrompt.month).padStart(2, '0')}-{String(pendingSavingsPlanPrompt.day).padStart(2, '0')}
              </div>
              <h3 className="text-lg font-bold text-[#F2E8D5]">
                የወርሃዊ ቁጠባ ጊዜዎ ደርሷል!
              </h3>
              <p className="text-xs text-[#CBD5E1]">
                {pendingSavingsPlanPrompt.plan.title} ·{' '}
                <strong className="font-mono-tabular text-emerald-300">
                  {pendingSavingsPlanPrompt.plan.monthlyAmount.toLocaleString()} ብር
                </strong>
              </p>
              <p className="text-[11px] text-amber-300/90 pt-1">
                ማሳሰቢያ፡ የግል የቁጠባ መዝገብ ብቻ ነው (ምንም ዓይነት ራስ-ሰር የባንክ ገንዘብ ዝውውር አይፈጸምም)።
              </p>
            </div>
            <div className="grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => confirmSavingsPlanPrompt(true)}
                className="min-h-[44px] py-2.5 px-4 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold"
              >
                YES / አረጋግጥ (መዝግብ)
              </button>
              <button
                type="button"
                onClick={dismissSavingsPlanPrompt}
                className="min-h-[44px] py-2.5 px-4 rounded-xl bg-[#27231C] border border-[#38332C] text-[#D8CFC0] text-xs font-bold"
              >
                LATER / በኋላ
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Daily Schedule Start & End Full-Screen Alarm Overlay */}
      {activeDailyAlarm && (
        <div className="fixed inset-0 z-[97] bg-black/85 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-[#181612] yt-gold-frame rounded-2xl max-w-md w-full p-6 space-y-5 shadow-2xl">
            {activeDailyAlarm.kind === 'START' ? (
              <>
                <div className="space-y-1.5">
                  <div className="text-xs font-bold text-[#C8AA6E]">የቀን ውሎ · START ALARM</div>
                  <h3 className="text-xl font-bold text-[#F2E8D5]">
                    ሰላም {dailyUserName.trim() || 'ወዳጄ'}! አሁን {activeDailyAlarm.program.startTimeHHMM} ሰዓት ሆኗል።
                  </h3>
                  <div className="text-base font-semibold text-emerald-300">
                    {activeDailyAlarm.program.title}
                  </div>
                  {activeDailyAlarm.program.description && (
                    <p className="text-xs text-[#B5AB99]">{activeDailyAlarm.program.description}</p>
                  )}
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => startSmartProgramNow(activeDailyAlarm.program.id)}
                    className="min-h-[44px] px-3 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold"
                  >
                    እሺ / START
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      snoozeSmartProgram(
                        activeDailyAlarm.program.id,
                        appPreferences.alarmSnoozeMinutes ?? 5
                      )
                    }
                    className="min-h-[44px] px-3 py-2.5 rounded-xl bg-amber-600 hover:bg-amber-500 text-white text-xs font-bold"
                  >
                    በኋላ {appPreferences.alarmSnoozeMinutes ?? 5}m / SNOOZE
                  </button>
                  <button
                    type="button"
                    onClick={dismissDailyAlarm}
                    className="min-h-[44px] px-3 py-2.5 rounded-xl bg-[#25221B] text-[#D8CFC0] text-xs font-bold"
                  >
                    ዝም አድርግ / DISMISS
                  </button>
                </div>
              </>
            ) : (
              <>
                <div className="space-y-1.5">
                  <div className="text-xs font-bold text-sky-400">የቀን ውሎ · END-TIME CHECK-IN</div>
                  <h3 className="text-lg font-bold text-[#F2E8D5]">
                    የ{activeDailyAlarm.program.title} ፕሮግራም ጊዜ ተጠናቋል። ተግባሩን ጨርሰሃል?
                  </h3>
                  <p className="text-xs font-mono-tabular text-[#9C9283]">
                    {activeDailyAlarm.program.startTimeHHMM} – {activeDailyAlarm.program.endTimeHHMM}
                  </p>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => resolveDailyEndCheckIn(activeDailyAlarm.program.id, 'YES')}
                    className="min-h-[44px] px-3 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold"
                  >
                    YES / ጨርሻለሁ
                  </button>
                  <button
                    type="button"
                    onClick={() => resolveDailyEndCheckIn(activeDailyAlarm.program.id, 'NO')}
                    className="min-h-[44px] px-3 py-2.5 rounded-xl bg-rose-700 hover:bg-rose-600 text-white text-xs font-bold"
                  >
                    NO / አልጨረስኩም
                  </button>
                  <button
                    type="button"
                    onClick={() => resolveDailyEndCheckIn(activeDailyAlarm.program.id, 'CONTINUE', 15)}
                    className="min-h-[44px] px-3 py-2.5 rounded-xl bg-sky-600 hover:bg-sky-500 text-white text-xs font-bold"
                  >
                    +15m ቀጥል / CONTINUE
                  </button>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Zodiac Expanded Daytime Notification Popup */}
      {activeZodiacNotifPopup && (
        <div className="fixed inset-0 z-[98] bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-[#0A1128] border border-[#2DD4BF]/50 rounded-2xl max-w-lg w-full p-6 space-y-4 shadow-2xl text-[#F8FAFC] max-h-[85vh] overflow-y-auto">
            <div className="space-y-1">
              <div className="text-xs font-mono-tabular text-[#2DD4BF]">
                YT / ኮከብ / · {activeZodiacNotifPopup.timeLabel}
              </div>
              <h3 className="text-lg font-bold text-[#F8FAFC]">{activeZodiacNotifPopup.title}</h3>
              <p className="text-xs text-[#CBD5E1]">{activeZodiacNotifPopup.summary}</p>
            </div>
            <div className="p-3.5 rounded-xl bg-[#0F172A] border border-[#334155] space-y-1.5 text-xs text-[#E2E8F0]">
              {activeZodiacNotifPopup.expandedLines.map((line, i) => (
                <div key={i} className="leading-relaxed">{line}</div>
              ))}
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <button
                type="button"
                onClick={() => respondZodiacNotification('DONE')}
                className="min-h-[44px] px-3 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold"
              >
                DONE
              </button>
              <button
                type="button"
                onClick={() => respondZodiacNotification('LATER')}
                className="min-h-[44px] px-3 py-2 rounded-xl bg-[#1E1B4B] border border-[#A78BFA]/50 text-[#E2E8F0] text-xs font-bold"
              >
                REMIND LATER
              </button>
              <button
                type="button"
                onClick={() => {
                  dismissZodiacNotifPopup();
                  onNavigateDestination({ root: 'yibe', yibeSection: 'astrology' });
                }}
                className="min-h-[44px] px-3 py-2 rounded-xl bg-[#2DD4BF] text-[#052E16] text-xs font-extrabold"
              >
                OPEN YT / ኮከብ /
              </button>
              <button
                type="button"
                onClick={() => respondZodiacNotification('DISMISS')}
                className="min-h-[44px] px-3 py-2 rounded-xl bg-[#1E293B] text-[#94A3B8] text-xs font-bold"
              >
                DISMISS
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
