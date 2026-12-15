import React, { useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'motion/react';
import {
  Building2,
  Calculator,
  CalendarCheck,
  CalendarDays,
  ChefHat,
  ChevronDown,
  Clapperboard,
  Compass,
  CreditCard,
  Download,
  Dumbbell,
  FileCheck2,
  FileSpreadsheet,
  FileText,
  Film,
  Home,
  Landmark,
  Layers,
  LayoutGrid,
  Lock,
  Mail,
  Map as MapIcon,
  MapPin,
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  PiggyBank,
  Ruler,
  Settings,
  Shirt,
  ShoppingBag,
  ShoppingBasket,
  Sparkles,
  Star,
  Table2,
  Utensils,
  Video,
  X,
} from 'lucide-react';
import { YtStoreProvider, useYtStore } from './context/YtStoreContext';
import {
  RootSection,
  ServeySectionId,
  YibeSectionId,
  YouTubeSectionId,
} from './types/yt';
import { YtHomeView } from './components/YtHomeView';
import { GlobalHeaderBar } from './components/GlobalHeaderBar';
import { ServeyView } from './components/servey/ServeyView';
import { YibeHomeView } from './components/yibe/YibeHomeView';
import { BankAccView } from './components/yibe/BankAccView';
import { IdCardView } from './components/yibe/IdCardView';
import { EmailSocialView } from './components/yibe/EmailSocialView';
import { GymView } from './components/yibe/GymView';
import { PurchaseListsView } from './components/yibe/PurchaseListsView';
import { AsbezaView } from './components/yibe/AsbezaView';
import { DailyScheduleView } from './components/yibe/DailyScheduleView';
import { MonthlyTrackerView } from './components/yibe/MonthlyTrackerView';
import { SavingsView } from './components/yibe/SavingsView';
import { AstrologyView } from './components/yibe/AstrologyView';
import { RecipesView } from './components/yibe/RecipesView';
import { SecuritySettingsView } from './components/yibe/VaultGate';
import { YouTubeView } from './components/youtube/YouTubeView';
import { PdfFormsManagerView } from './components/servey/PdfFormsManagerView';
import { GlobalSearchDestination } from './utils/globalSearch';

const SERVEY_TREE_ITEMS: {
  id: ServeySectionId;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}[] = [
  { id: 'drawplan', label: 'draw plan (SITE / 3D)/', icon: Ruler },
  { id: 'house_valuation', label: 'ግምት/', icon: FileText },
  { id: 'zone_classification', label: 'የቀጠና ምደባ/', icon: MapPin },
  { id: 'zone_lease_years', label: 'ቀጠና የሊዝ አመት/', icon: Table2 },
  { id: 'land_admin', label: 'የከተማ መሬት አስተዳደር/', icon: Building2 },
  { id: 'calculator', label: 'Calculator (Scientific)/', icon: Calculator },
  { id: 'holding_verification', label: 'የይዞታ ማረጋገጫ አሰጣጥ/', icon: FileCheck2 },
  { id: 'house_map', label: 'የቤት ካርታ አሰጣጥ/', icon: MapIcon },
  { id: 'old_to_lease', label: 'ነባር ይዞታ ወደ ሊዝ/', icon: Layers },
  { id: 'site_plan', label: 'የከተማ ቦታ ሳይት/', icon: Compass },
];

const YIBE_TREE_ITEMS: {
  id: YibeSectionId;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}[] = [
  { id: 'daily_schedule', label: 'የቀን ዉሎ/', icon: CalendarCheck },
  { id: 'monthly_tracker', label: 'ወርሃዊ መከታተያ/', icon: CalendarDays },
  { id: 'savings', label: 'ቁጠባ/', icon: PiggyBank },
  { id: 'astrology', label: 'ኮከብ/', icon: Star },
  { id: 'recipes', label: 'ምግብ · የምግብ አሰራር/', icon: ChefHat },
  { id: 'gym', label: 'GYM/', icon: Dumbbell },
  { id: 'bank_acc', label: 'Bank Acc/', icon: Landmark },
  { id: 'id_card', label: 'መታወቂያ (ID Card)/', icon: CreditCard },
  { id: 'email', label: 'Email & Social/', icon: Mail },
  { id: 'asbeza', label: 'asbeza/', icon: ShoppingBasket },
  { id: 'food', label: 'food/', icon: Utensils },
  { id: 'items_to_buy', label: 'የሚገዙ እቃ/', icon: ShoppingBag },
  { id: 'clothing', label: 'የሚገዙ ልብሶች/', icon: Shirt },
  { id: 'cosmotics', label: 'cosmotics/', icon: Sparkles },
];

const YOUTUBE_TREE_ITEMS: {
  id: YouTubeSectionId;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}[] = [
  { id: 'record', label: 'record/', icon: Video },
  { id: 'video_edit', label: 'Video edit/', icon: Film },
];

const SMOOTH_EASE = [0.16, 1, 0.3, 1] as const;

function YtAppShell() {
  const { isPrivacyCurtainActive } = useYtStore();

  const [rootSection, setRootSection] = useState<RootSection>('home');
  const [serveySection, setServeySection] = useState<ServeySectionId>('servey_home');
  const [yibeSection, setYibeSection] = useState<YibeSectionId>('yibe_home');
  const [youtubeSection, setYoutubeSection] = useState<YouTubeSectionId>('youtube_home');
  const [focusedTrackerDateIso, setFocusedTrackerDateIso] = useState<string | undefined>(undefined);

  const [desktopDrawerOpen, setDesktopDrawerOpen] = useState(true);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  // Subsections inside column drawer remain collapsed until tapped
  const [serveyExpanded, setServeyExpanded] = useState(false);
  const [yibeExpanded, setYibeExpanded] = useState(false);
  const [youtubeExpanded, setYoutubeExpanded] = useState(false);

  const navigateHome = () => {
    setRootSection('home');
    setMobileMenuOpen(false);
  };

  const navigateServey = (id: ServeySectionId = 'servey_home') => {
    setRootSection('servey');
    setServeySection(id);
    setMobileMenuOpen(false);
  };

  const navigateYibe = (id: YibeSectionId = 'yibe_home', dateIso?: string) => {
    setRootSection('yibe');
    setYibeSection(id);
    if (dateIso) setFocusedTrackerDateIso(dateIso);
    setMobileMenuOpen(false);
  };

  const navigateYouTube = (id: YouTubeSectionId = 'youtube_home') => {
    setRootSection('youtube');
    setYoutubeSection(id);
    setMobileMenuOpen(false);
  };

  const navigateFormsPdf = () => {
    setRootSection('forms_pdf');
    setMobileMenuOpen(false);
  };

  const handleGlobalSearchNavigate = (dest: GlobalSearchDestination) => {
    if (dest.root === 'forms_pdf' || dest.serveySection === 'forms_pdf') {
      navigateFormsPdf();
    } else if (dest.root === 'servey' || dest.root === 'survey') {
      navigateServey(dest.serveySection ?? 'servey_home');
    } else if (dest.root === 'yibe') {
      navigateYibe(dest.yibeSection ?? 'yibe_home', dest.dateIso);
    } else if (dest.root === 'youtube') {
      navigateYouTube(dest.youtubeSection ?? 'youtube_home');
    } else {
      navigateHome();
    }
  };

  const isSurveyActive = rootSection === 'servey' || rootSection === 'survey';

  const topNavItems = [
    {
      id: 'home',
      label: 'Home',
      active: rootSection === 'home',
      onClick: navigateHome,
    },
    {
      id: 'servey',
      label: 'Survey',
      active: isSurveyActive,
      onClick: () => navigateServey('servey_home'),
    },
    {
      id: 'yibe',
      label: 'Yibe',
      active:
        rootSection === 'yibe' &&
        yibeSection !== 'daily_schedule' &&
        yibeSection !== 'security_settings',
      onClick: () => navigateYibe('yibe_home'),
    },
    {
      id: 'youtube',
      label: 'YouTube',
      active: rootSection === 'youtube',
      onClick: () => navigateYouTube('youtube_home'),
    },
    {
      id: 'forms_pdf',
      label: 'ቅፅ',
      active: rootSection === 'forms_pdf',
      onClick: navigateFormsPdf,
    },
    {
      id: 'daily_schedule',
      label: 'የቀን ዉሎ',
      active: rootSection === 'yibe' && yibeSection === 'daily_schedule',
      onClick: () => navigateYibe('daily_schedule'),
    },
    {
      id: 'settings',
      label: 'Settings',
      active: rootSection === 'yibe' && yibeSection === 'security_settings',
      onClick: () => navigateYibe('security_settings'),
    },
  ];

  const renderDrawerContent = () => (
    <div className="p-4 space-y-4">
      <div className="flex items-center justify-between px-2">
        <span className="text-[11px] font-mono-tabular font-bold tracking-wider uppercase text-[#C8AA6E]">
          ROOT · YT/
        </span>
        <button
          type="button"
          onClick={() => setDesktopDrawerOpen(false)}
          aria-label="Collapse navigation drawer"
          className="hidden lg:inline-flex items-center justify-center w-8 h-8 rounded-lg text-[#B5AB99] hover:text-[#F2E8D5] hover:bg-[#242424] transition-colors"
        >
          <PanelLeftClose className="w-4 h-4" />
        </button>
      </div>

      {/* Home Shortcut */}
      <button
        type="button"
        onClick={navigateHome}
        className={`w-full text-left px-3 py-2.5 rounded-xl text-sm font-semibold flex items-center gap-3 min-h-[44px] transition-colors ${
          rootSection === 'home'
            ? 'bg-[#F2E8D5] text-[#171717] shadow-sm'
            : 'bg-[#1D1C19] text-[#E6DEC8] hover:bg-[#25231D] border border-[#C8AA6E]/20'
        }`}
      >
        <Home
          className={`w-4 h-4 shrink-0 ${
            rootSection === 'home' ? 'text-[#171717]' : 'text-[#C8AA6E]'
          }`}
        />
        <span className="truncate">Survey, Yibe &amp; YouTube</span>
      </button>

      {/* Primary Section 1: Survey/ Column Group */}
      <div className="space-y-1.5">
        <button
          type="button"
          onClick={() => setServeyExpanded((v) => !v)}
          className={`w-full text-left px-3 py-2.5 rounded-xl text-sm font-bold flex items-center justify-between min-h-[44px] transition-colors ${
            isSurveyActive
              ? 'bg-[#26231D] text-[#F2E8D5] border border-[#C8AA6E]/40'
              : 'text-[#D8CFC0] hover:bg-[#222222] border border-transparent'
          }`}
        >
          <span className="flex items-center gap-2.5 min-w-0">
            <Building2 className="w-4 h-4 text-[#C8AA6E] shrink-0" />
            <span className="truncate">Survey/</span>
          </span>
          <motion.span
            animate={{ rotate: serveyExpanded ? 0 : -90 }}
            transition={{ duration: 0.16, ease: SMOOTH_EASE }}
          >
            <ChevronDown className="w-4 h-4 text-[#C8AA6E]" />
          </motion.span>
        </button>

        <AnimatePresence initial={false}>
          {serveyExpanded && (
            <motion.div
              initial={{ opacity: 0, height: 0 }}
              animate={{ opacity: 1, height: 'auto' }}
              exit={{ opacity: 0, height: 0 }}
              transition={{ duration: 0.18, ease: SMOOTH_EASE }}
              className="overflow-hidden"
            >
              <div className="pl-2.5 space-y-0.5 border-l border-[#C8AA6E]/25 ml-3.5 pt-1">
                {SERVEY_TREE_ITEMS.map((item) => {
                  const Icon = item.icon;
                  const active = isSurveyActive && serveySection === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => navigateServey(item.id)}
                      className={`w-full text-left px-2.5 py-2 rounded-lg text-xs transition-colors min-h-[38px] flex items-center gap-2.5 ${
                        active
                          ? 'bg-[#F2E8D5] text-[#171717] font-semibold shadow-sm'
                          : 'text-[#D8CFC0] hover:bg-[#23211C]'
                      }`}
                    >
                      <Icon
                        className={`w-3.5 h-3.5 shrink-0 ${
                          active ? 'text-[#171717]' : 'text-[#C8AA6E]'
                        }`}
                      />
                      <span className="truncate">{item.label}</span>
                    </button>
                  );
                })}
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Primary Section 2: Yibe/ Column Group */}
      <div className="space-y-1.5">
        <button
          type="button"
          onClick={() => setYibeExpanded((v) => !v)}
          className={`w-full text-left px-3 py-2.5 rounded-xl text-sm font-bold flex items-center justify-between min-h-[44px] transition-colors ${
            rootSection === 'yibe'
              ? 'bg-[#26231D] text-[#F2E8D5] border border-[#C8AA6E]/40'
              : 'text-[#D8CFC0] hover:bg-[#222222] border border-transparent'
          }`}
        >
          <span className="flex items-center gap-2.5 min-w-0">
            <LayoutGrid className="w-4 h-4 text-[#C8AA6E] shrink-0" />
            <span className="truncate">Yibe/</span>
          </span>
          <motion.span
            animate={{ rotate: yibeExpanded ? 0 : -90 }}
            transition={{ duration: 0.16, ease: SMOOTH_EASE }}
          >
            <ChevronDown className="w-4 h-4 text-[#C8AA6E]" />
          </motion.span>
        </button>

        <AnimatePresence initial={false}>
          {yibeExpanded && (
            <motion.div
              initial={{ opacity: 0, height: 0 }}
              animate={{ opacity: 1, height: 'auto' }}
              exit={{ opacity: 0, height: 0 }}
              transition={{ duration: 0.18, ease: SMOOTH_EASE }}
              className="overflow-hidden"
            >
              <div className="pl-2.5 space-y-0.5 border-l border-[#C8AA6E]/25 ml-3.5 pt-1">
                {YIBE_TREE_ITEMS.map((item) => {
                  const Icon = item.icon;
                  const active = rootSection === 'yibe' && yibeSection === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => navigateYibe(item.id)}
                      className={`w-full text-left px-2.5 py-2 rounded-lg text-xs transition-colors min-h-[38px] flex items-center gap-2.5 ${
                        active
                          ? 'bg-[#F2E8D5] text-[#171717] font-semibold shadow-sm'
                          : 'text-[#D8CFC0] hover:bg-[#23211C]'
                      }`}
                    >
                      <Icon
                        className={`w-3.5 h-3.5 shrink-0 ${
                          active ? 'text-[#171717]' : 'text-[#C8AA6E]'
                        }`}
                      />
                      <span className="truncate">{item.label}</span>
                    </button>
                  );
                })}
                <button
                  type="button"
                  onClick={() => navigateYibe('security_settings')}
                  className={`w-full text-left px-2.5 py-2 rounded-lg text-xs transition-colors min-h-[38px] flex items-center gap-2.5 ${
                    rootSection === 'yibe' && yibeSection === 'security_settings'
                      ? 'bg-[#F2E8D5] text-[#171717] font-semibold shadow-sm'
                      : 'text-[#D8CFC0] hover:bg-[#23211C]'
                  }`}
                >
                  <Settings
                    className={`w-3.5 h-3.5 shrink-0 ${
                      rootSection === 'yibe' && yibeSection === 'security_settings'
                        ? 'text-[#171717]'
                        : 'text-[#C8AA6E]'
                    }`}
                  />
                  <span className="truncate">Settings &amp; Backup</span>
                </button>
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Primary Section 3: YouTube/ Column Group */}
      <div className="space-y-1.5">
        <button
          type="button"
          onClick={() => setYoutubeExpanded((v) => !v)}
          className={`w-full text-left px-3 py-2.5 rounded-xl text-sm font-bold flex items-center justify-between min-h-[44px] transition-colors ${
            rootSection === 'youtube'
              ? 'bg-[#26231D] text-[#F2E8D5] border border-[#C8AA6E]/40'
              : 'text-[#D8CFC0] hover:bg-[#222222] border border-transparent'
          }`}
        >
          <span className="flex items-center gap-2.5 min-w-0">
            <Clapperboard className="w-4 h-4 text-red-400 shrink-0" />
            <span className="truncate">YouTube/</span>
          </span>
          <motion.span
            animate={{ rotate: youtubeExpanded ? 0 : -90 }}
            transition={{ duration: 0.16, ease: SMOOTH_EASE }}
          >
            <ChevronDown className="w-4 h-4 text-[#C8AA6E]" />
          </motion.span>
        </button>

        <AnimatePresence initial={false}>
          {youtubeExpanded && (
            <motion.div
              initial={{ opacity: 0, height: 0 }}
              animate={{ opacity: 1, height: 'auto' }}
              exit={{ opacity: 0, height: 0 }}
              transition={{ duration: 0.18, ease: SMOOTH_EASE }}
              className="overflow-hidden"
            >
              <div className="pl-2.5 space-y-0.5 border-l border-[#C8AA6E]/25 ml-3.5 pt-1">
                {YOUTUBE_TREE_ITEMS.map((item) => {
                  const Icon = item.icon;
                  const active = rootSection === 'youtube' && youtubeSection === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => navigateYouTube(item.id)}
                      className={`w-full text-left px-2.5 py-2 rounded-lg text-xs transition-colors min-h-[38px] flex items-center gap-2.5 ${
                        active
                          ? 'bg-[#F2E8D5] text-[#171717] font-semibold shadow-sm'
                          : 'text-[#D8CFC0] hover:bg-[#23211C]'
                      }`}
                    >
                      <Icon
                        className={`w-3.5 h-3.5 shrink-0 ${
                          active ? 'text-[#171717]' : 'text-[#C8AA6E]'
                        }`}
                      />
                      <span className="truncate">{item.label}</span>
                    </button>
                  );
                })}
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Direct Root Section 4: yt/ቅፅ */}
      <button
        type="button"
        onClick={navigateFormsPdf}
        className={`w-full text-left px-3 py-2.5 rounded-xl text-sm font-bold flex items-center gap-2.5 min-h-[44px] transition-colors ${
          rootSection === 'forms_pdf'
            ? 'bg-[#F2E8D5] text-[#171717] shadow-sm'
            : 'text-[#D8CFC0] hover:bg-[#222222] border border-transparent'
        }`}
      >
        <FileSpreadsheet
          className={`w-4 h-4 shrink-0 ${
            rootSection === 'forms_pdf' ? 'text-[#171717]' : 'text-[#C8AA6E]'
          }`}
        />
        <span className="truncate">ቅፅ/</span>
      </button>

      {/* Mobile Download Android ZIP */}
      <div className="pt-3 border-t border-[#C8AA6E]/25 lg:hidden">
        <a
          href="/YT_Android_Project.zip"
          download="YT_Android_Project.zip"
          className="w-full inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-[#F2E8D5] text-[#141414] text-xs font-semibold min-h-[44px]"
        >
          <Download className="w-4 h-4" />
          <span>Download Android Studio ZIP</span>
        </a>
      </div>
    </div>
  );

  const viewKey =
    rootSection === 'home'
      ? 'home'
      : rootSection === 'forms_pdf'
      ? 'yt-forms-pdf'
      : isSurveyActive
      ? `servey-${serveySection}`
      : rootSection === 'youtube'
      ? `youtube-${youtubeSection}`
      : `yibe-${yibeSection}`;

  return (
    <MotionConfig reducedMotion="user">
      <div className="min-h-screen bg-[#141414] text-[#F4EDE1] flex flex-col">
        {/* Privacy Screen Curtain (when tab is hidden) */}
        {isPrivacyCurtainActive && (
          <div className="fixed inset-0 z-50 bg-[#0D0D0D] text-[#F4EDE1] flex flex-col items-center justify-center p-6 text-center">
            <Lock className="w-10 h-10 text-[#C8AA6E] mb-3" />
            <div className="text-lg font-bold">YT Privacy Screen Active</div>
            <p className="text-sm text-[#B5AB99] mt-1">
              Personal information is hidden while in background.
            </p>
          </div>
        )}

        {/* 3-Zone Top Bar Contract */}
        <header className="sticky top-0 z-40 bg-[#181818]/92 backdrop-blur-md border-b border-[#C8AA6E]/30 px-4 md:px-6 h-14 flex items-center justify-between gap-6">
          {/* Zone 1: Column Drawer Toggle + Single-line Brand Wordmark */}
          <div className="flex items-center gap-2.5 shrink-0">
            <button
              type="button"
              onClick={() => setMobileMenuOpen((v) => !v)}
              aria-label="Toggle navigation drawer"
              className="lg:hidden p-2 -ml-2 rounded-lg hover:bg-[#242424] text-[#F4EDE1] min-w-[44px] min-h-[44px] flex items-center justify-center transition-colors"
            >
              {mobileMenuOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
            </button>
            <button
              type="button"
              onClick={() => setDesktopDrawerOpen((v) => !v)}
              aria-label={desktopDrawerOpen ? 'Hide column drawer' : 'Show column drawer'}
              className="hidden lg:inline-flex p-2 -ml-2 rounded-lg hover:bg-[#242424] text-[#C8AA6E] min-w-[40px] min-h-[40px] items-center justify-center transition-colors"
            >
              {desktopDrawerOpen ? (
                <PanelLeftClose className="w-4 h-4" />
              ) : (
                <PanelLeftOpen className="w-4 h-4" />
              )}
            </button>
            <button
              type="button"
              onClick={navigateHome}
              className="flex items-center gap-2 text-lg font-bold tracking-tight text-[#F2E8D5] hover:text-[#C8AA6E] transition-colors whitespace-nowrap shrink-0"
            >
              <span className="w-7 h-7 rounded-lg bg-gradient-to-br from-[#F2E8D5] to-[#C8AA6E] text-[#141414] text-xs font-extrabold flex items-center justify-center shadow-sm">
                YT
              </span>
              <span>YT</span>
            </button>
          </div>

          {/* Zone 2: Clean single-line text nav links with animated underline */}
          <nav className="hidden md:flex items-center gap-5 text-sm font-medium text-[#B5AB99]">
            {topNavItems.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={item.onClick}
                className={`relative whitespace-nowrap shrink-0 transition-colors hover:text-[#F4EDE1] py-1.5 ${
                  item.active ? 'text-[#F2E8D5] font-semibold' : ''
                }`}
              >
                {item.label}
                {item.active && (
                  <motion.span
                    layoutId="yt-nav-underline"
                    transition={{ duration: 0.18, ease: SMOOTH_EASE }}
                    className="absolute left-0 right-0 bottom-0 h-0.5 bg-[#C8AA6E] rounded-full"
                  />
                )}
              </button>
            ))}
          </nav>

          {/* Zone 3: 1 Primary Action */}
          <div className="flex items-center shrink-0">
            <a
              href="/YT_Android_Project.zip"
              download="YT_Android_Project.zip"
              className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-[#141414] bg-[#F2E8D5] hover:bg-[#C8AA6E] rounded-lg transition-colors whitespace-nowrap shrink-0 min-h-[40px] shadow-sm"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Android ZIP</span>
            </a>
          </div>
        </header>

        {/* Live Ethiopian/Gregorian Clock + Global Search + Monthly Savings Alarm Banner */}
        <GlobalHeaderBar onNavigateDestination={handleGlobalSearchNavigate} />

        {/* Mobile Slide-Over Animated Drawer */}
        <AnimatePresence>
          {mobileMenuOpen && (
            <>
              <motion.div
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: 0.18 }}
                onClick={() => setMobileMenuOpen(false)}
                className="fixed inset-0 top-14 z-40 bg-black/65 backdrop-blur-sm lg:hidden"
              />
              <motion.aside
                initial={{ x: '-100%' }}
                animate={{ x: 0 }}
                exit={{ x: '-100%' }}
                transition={{ duration: 0.22, ease: SMOOTH_EASE }}
                className="fixed top-14 left-0 bottom-0 w-76 max-w-[85vw] z-50 bg-[#171717] border-r border-[#C8AA6E]/30 overflow-y-auto yt-scroll shadow-2xl lg:hidden"
              >
                {renderDrawerContent()}
              </motion.aside>
            </>
          )}
        </AnimatePresence>

        {/* Main Column Drawer + Workspace Viewport */}
        <div
          className={`flex-1 w-full mx-auto flex ${
            isSurveyActive && serveySection === 'drawplan' ? 'max-w-none' : 'max-w-[1440px]'
          }`}
        >
          {/* Desktop Collapsible Column Drawer */}
          <AnimatePresence initial={false}>
            {desktopDrawerOpen && (
              <motion.aside
                initial={{ width: 0, opacity: 0 }}
                animate={{ width: 276, opacity: 1 }}
                exit={{ width: 0, opacity: 0 }}
                transition={{ duration: 0.22, ease: SMOOTH_EASE }}
                className="hidden lg:block shrink-0 border-r border-[#C8AA6E]/25 bg-[#171717]/95 overflow-hidden"
              >
                <div className="w-[276px] h-[calc(100vh-3.5rem)] sticky top-14 overflow-y-auto yt-scroll">
                  {renderDrawerContent()}
                </div>
              </motion.aside>
            )}
          </AnimatePresence>

          {/* Main Smooth Animated Viewport */}
          <main
            className={`flex-1 min-w-0 ${
              isSurveyActive && serveySection === 'drawplan'
                ? 'p-2 md:p-3 pb-4'
                : 'p-4 md:p-6 pb-24 lg:pb-10'
            }`}
          >
            <AnimatePresence mode="wait">
              <motion.div
                key={viewKey}
                initial={{ opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: -6 }}
                transition={{ duration: 0.18, ease: SMOOTH_EASE }}
              >
                {rootSection === 'home' && (
                  <YtHomeView
                    onOpenServey={(sec) =>
                      sec === 'forms_pdf'
                        ? navigateFormsPdf()
                        : navigateServey(sec ?? 'servey_home')
                    }
                    onOpenYibe={(sec) => navigateYibe(sec ?? 'yibe_home')}
                    onOpenYouTube={(sec) => navigateYouTube(sec ?? 'youtube_home')}
                    onOpenFormsPdf={navigateFormsPdf}
                  />
                )}

                {isSurveyActive && (
                  <ServeyView
                    activeSection={serveySection}
                    onSelectSection={setServeySection}
                  />
                )}

                {rootSection === 'forms_pdf' && (
                  <div className="space-y-4">
                    <div className="flex flex-wrap items-center gap-4">
                      <button
                        type="button"
                        onClick={navigateHome}
                        className="text-xs font-medium text-[#B5AB99] hover:text-[#F2E8D5] min-h-[36px] inline-flex items-center transition-colors"
                      >
                        ← YT Home (Survey, Yibe, YouTube &amp; ቅፅ)
                      </button>
                    </div>
                    <PdfFormsManagerView />
                  </div>
                )}

                {rootSection === 'youtube' && (
                  <div className="space-y-4">
                    <div className="flex flex-wrap items-center gap-4">
                      <button
                        type="button"
                        onClick={navigateHome}
                        className="text-xs font-medium text-[#B5AB99] hover:text-[#F2E8D5] min-h-[36px] inline-flex items-center transition-colors"
                      >
                        ← YT Home (Survey, Yibe &amp; YouTube)
                      </button>
                    </div>
                    <YouTubeView
                      activeSection={youtubeSection}
                      onSelectSection={setYoutubeSection}
                    />
                  </div>
                )}

                {rootSection === 'yibe' && (
                  <div className="space-y-4">
                    <div className="flex flex-wrap items-center gap-4">
                      <button
                        type="button"
                        onClick={navigateHome}
                        className="text-xs font-medium text-[#B5AB99] hover:text-[#F2E8D5] min-h-[36px] inline-flex items-center transition-colors"
                      >
                        ← YT Home (Survey, Yibe &amp; YouTube)
                      </button>
                      {yibeSection !== 'yibe_home' && (
                        <button
                          type="button"
                          onClick={() => setYibeSection('yibe_home')}
                          className="text-xs font-medium text-[#C8AA6E] hover:text-[#F2E8D5] min-h-[36px] inline-flex items-center transition-colors"
                        >
                          ← Back to Yibe Home
                        </button>
                      )}
                    </div>

                    {yibeSection === 'yibe_home' && (
                      <YibeHomeView onSelectSection={(sec) => setYibeSection(sec)} />
                    )}
                    {yibeSection === 'daily_schedule' && <DailyScheduleView />}
                    {yibeSection === 'monthly_tracker' && (
                      <MonthlyTrackerView initialDateIso={focusedTrackerDateIso} />
                    )}
                    {yibeSection === 'savings' && <SavingsView />}
                    {yibeSection === 'astrology' && <AstrologyView />}
                    {yibeSection === 'recipes' && <RecipesView />}
                    {yibeSection === 'gym' && <GymView />}
                    {yibeSection === 'bank_acc' && <BankAccView />}
                    {yibeSection === 'id_card' && <IdCardView />}
                    {yibeSection === 'email' && <EmailSocialView />}
                    {yibeSection === 'items_to_buy' && <PurchaseListsView mode="items_to_buy" />}
                    {yibeSection === 'clothing' && <PurchaseListsView mode="clothing" />}
                    {yibeSection === 'cosmotics' && <PurchaseListsView mode="cosmotics" />}
                    {yibeSection === 'food' && <PurchaseListsView mode="food" />}
                    {yibeSection === 'asbeza' && <AsbezaView />}
                    {yibeSection === 'security_settings' && <SecuritySettingsView />}
                  </div>
                )}
              </motion.div>
            </AnimatePresence>
          </main>
        </div>
      </div>
    </MotionConfig>
  );
}

export default function App() {
  return (
    <YtStoreProvider>
      <YtAppShell />
    </YtStoreProvider>
  );
}
