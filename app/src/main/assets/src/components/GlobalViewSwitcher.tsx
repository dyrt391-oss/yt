import React, { useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  CheckSquare,
  Edit3,
  Eye,
  EyeOff,
  FileText,
  Grid2x2,
  Image as ImageIcon,
  LayoutGrid,
  List,
  ListChecks,
  RotateCcw,
  SlidersHorizontal,
  Square,
  Star,
  Trash2,
  X,
} from 'lucide-react';
import {
  GLOBAL_VIEW_MODES,
  GlobalDisplayItem,
  GlobalSortDir,
  GlobalSortField,
  GlobalViewMode,
  SectionDisplayConfig,
} from '../utils/globalDisplayPrefs';
import { MediaPreview } from './yibe/MediaPreview';

export function getViewModeIcon(mode: GlobalViewMode, className = 'w-4 h-4') {
  switch (mode) {
    case 'list':
      return <List className={className} />;
    case 'grid':
      return <Grid2x2 className={className} />;
    case 'detailed_list':
      return <ListChecks className={className} />;
    case 'small_thumbnail':
      return <LayoutGrid className={className} />;
    case 'large_thumbnail':
      return <ImageIcon className={className} />;
  }
}

interface GlobalSectionToolbarProps {
  sectionTitle: string;
  config: SectionDisplayConfig;
  visibleCount: number;
  hiddenCount: number;
  onChangeViewMode: (mode: GlobalViewMode) => void;
  onChangeSort: (field: GlobalSortField, dir: GlobalSortDir) => void;
  onToggleShowHidden: () => void;
  onResetSection: () => void;
  allowMultiSelect?: boolean;
  multiSelectActive?: boolean;
  selectedCount?: number;
  onToggleMultiSelect?: () => void;
  onSelectAll?: () => void;
  onClearSelection?: () => void;
  onBulkHideOrUnhide?: (hide: boolean) => void;
  onBulkDelete?: () => void;
}

export function GlobalSectionToolbar({
  sectionTitle,
  config,
  visibleCount,
  hiddenCount,
  onChangeViewMode,
  onChangeSort,
  onToggleShowHidden,
  onResetSection,
  allowMultiSelect = true,
  multiSelectActive = false,
  selectedCount = 0,
  onToggleMultiSelect,
  onSelectAll,
  onClearSelection,
  onBulkHideOrUnhide,
  onBulkDelete,
}: GlobalSectionToolbarProps) {
  const [settingsOpen, setSettingsOpen] = useState(false);

  const activeModeMeta =
    GLOBAL_VIEW_MODES.find((m) => m.id === config.viewMode) ?? GLOBAL_VIEW_MODES[0];

  return (
    <div className="bg-[#181818] border border-[#C8AA6E]/30 rounded-xl px-3 py-2 space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
        <div className="flex flex-wrap items-center gap-2">
          {/* Active View Dropdown / Settings Modal Trigger (File-Manager Teal Green active accent) */}
          <button
            type="button"
            onClick={() => setSettingsOpen(true)}
            className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-teal-500/15 border border-teal-400/50 text-teal-300 font-bold hover:bg-teal-500/25 transition-colors"
            title="View & Display Settings"
          >
            {getViewModeIcon(config.viewMode, 'w-3.5 h-3.5 text-teal-300')}
            <span>{activeModeMeta.shortLabel}</span>
            <SlidersHorizontal className="w-3 h-3 opacity-80" />
          </button>

          {/* 1-Tap 5-Mode Strip */}
          <div
            className="inline-flex items-center gap-0.5 p-0.5 rounded-lg bg-[#111111] border border-[#38332C]"
            role="group"
            aria-label="Global 5-Mode View Switcher"
          >
            {GLOBAL_VIEW_MODES.map((vm) => {
              const active = config.viewMode === vm.id;
              return (
                <button
                  key={vm.id}
                  type="button"
                  onClick={() => onChangeViewMode(vm.id)}
                  title={`${vm.label} (${vm.amharicLabel})`}
                  aria-label={vm.label}
                  className={`p-1.5 rounded-md transition-colors ${
                    active
                      ? 'bg-teal-500/20 text-teal-300 ring-1 ring-teal-400/50'
                      : 'text-[#8C8375] hover:text-[#F4EDE1]'
                  }`}
                >
                  {getViewModeIcon(vm.id, 'w-3.5 h-3.5')}
                </button>
              );
            })}
          </div>

          {/* Sort Field + Direction Quick Controls */}
          <div className="inline-flex items-center gap-1 bg-[#111111] border border-[#38332C] rounded-lg px-2 py-1">
            <ArrowUpDown className="w-3 h-3 text-teal-400" />
            <select
              value={config.sortField}
              onChange={(e) => {
                const f = e.target.value as GlobalSortField;
                onChangeSort(f, f === 'date' || f === 'size' ? 'desc' : 'asc');
              }}
              aria-label="Sort field"
              className="bg-transparent text-[11px] font-semibold text-[#F4EDE1] focus:outline-none"
            >
              <option value="date" className="bg-[#181818]">
                Date (ቀን)
              </option>
              <option value="name" className="bg-[#181818]">
                Name (ስም)
              </option>
              <option value="size" className="bg-[#181818]">
                Size (መጠን)
              </option>
              <option value="type" className="bg-[#181818]">
                Type (አይነት)
              </option>
            </select>
            <button
              type="button"
              onClick={() =>
                onChangeSort(config.sortField, config.sortDir === 'asc' ? 'desc' : 'asc')
              }
              aria-label="Toggle sort order"
              className="p-0.5 text-teal-300 hover:text-white"
              title={config.sortDir === 'asc' ? 'Ascending' : 'Descending'}
            >
              {config.sortDir === 'asc' ? (
                <ArrowUp className="w-3.5 h-3.5" />
              ) : (
                <ArrowDown className="w-3.5 h-3.5" />
              )}
            </button>
          </div>

          {/* Show Hidden Toggle */}
          <button
            type="button"
            onClick={onToggleShowHidden}
            className={`inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border text-[11px] font-semibold transition-colors ${
              config.showHidden
                ? 'bg-teal-500/15 border-teal-400/50 text-teal-300'
                : 'bg-[#111111] border-[#38332C] text-[#9C9283] hover:text-[#F4EDE1]'
            }`}
          >
            {config.showHidden ? (
              <Eye className="w-3.5 h-3.5" />
            ) : (
              <EyeOff className="w-3.5 h-3.5" />
            )}
            <span>{hiddenCount > 0 ? `Hidden (${hiddenCount})` : 'Hidden'}</span>
          </button>

          {/* Multi-Select Toggle */}
          {allowMultiSelect && onToggleMultiSelect && (
            <button
              type="button"
              onClick={onToggleMultiSelect}
              className={`inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border text-[11px] font-semibold transition-colors ${
                multiSelectActive
                  ? 'bg-[#C8AA6E]/20 border-[#C8AA6E] text-[#F2E8D5]'
                  : 'bg-[#111111] border-[#38332C] text-[#9C9283] hover:text-[#F4EDE1]'
              }`}
            >
              <CheckSquare className="w-3.5 h-3.5" />
              <span>{multiSelectActive ? `Done (${selectedCount})` : 'Select'}</span>
            </button>
          )}
        </div>

        <div className="text-[11px] font-mono-tabular text-[#9C9283]">
          {visibleCount} item{visibleCount === 1 ? '' : 's'} · {activeModeMeta.amharicLabel}
        </div>
      </div>

      {/* Multi-Select Bulk Action Ribbon */}
      {multiSelectActive && (
        <div className="flex flex-wrap items-center gap-2 pt-1.5 border-t border-[#2E2A23] text-[11px]">
          <span className="font-bold text-[#C8AA6E]">{selectedCount} selected</span>
          {onSelectAll && (
            <button
              type="button"
              onClick={onSelectAll}
              className="px-2.5 py-1 rounded-md bg-[#242424] border border-[#38332C] text-[#F4EDE1] font-semibold"
            >
              Select All
            </button>
          )}
          {onClearSelection && (
            <button
              type="button"
              onClick={onClearSelection}
              className="px-2.5 py-1 rounded-md bg-[#242424] border border-[#38332C] text-[#9C9283]"
            >
              Clear
            </button>
          )}
          {onBulkHideOrUnhide && selectedCount > 0 && (
            <button
              type="button"
              onClick={() => onBulkHideOrUnhide(!config.showHidden)}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-teal-500/15 border border-teal-400/40 text-teal-300 font-semibold"
            >
              {config.showHidden ? <Eye className="w-3 h-3" /> : <EyeOff className="w-3 h-3" />}
              <span>{config.showHidden ? 'Unhide' : 'Hide'}</span>
            </button>
          )}
          {onBulkDelete && selectedCount > 0 && (
            <button
              type="button"
              onClick={onBulkDelete}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-red-950/60 border border-red-500/40 text-red-300 font-semibold"
            >
              <Trash2 className="w-3 h-3" />
              <span>Delete Selected</span>
            </button>
          )}
        </div>
      )}

      {/* Full File-Manager Style View & Sort Settings Modal */}
      {settingsOpen && (
        <div className="fixed inset-0 z-[75] bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-[#181818] border border-teal-500/40 rounded-2xl max-w-md w-full p-5 space-y-4 shadow-2xl">
            <div className="flex items-center justify-between pb-2 border-b border-[#2E2A23]">
              <div>
                <h3 className="text-sm font-bold text-[#F4EDE1]">View & Display Settings</h3>
                <p className="text-[11px] text-teal-300 truncate">{sectionTitle}</p>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={onResetSection}
                  className="inline-flex items-center gap-1 px-2 py-1 rounded text-[11px] text-[#9C9283] hover:text-white"
                >
                  <RotateCcw className="w-3 h-3" />
                  <span>Reset</span>
                </button>
                <button
                  type="button"
                  onClick={() => setSettingsOpen(false)}
                  className="p-1.5 rounded-lg bg-[#242424] text-[#D8CFC0]"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>

            {/* 5 Radio View Modes */}
            <div className="space-y-1.5">
              <div className="text-xs font-bold text-teal-300">View (ማሳያ አይነት)</div>
              {GLOBAL_VIEW_MODES.map((vm) => {
                const selected = config.viewMode === vm.id;
                return (
                  <button
                    key={vm.id}
                    type="button"
                    onClick={() => onChangeViewMode(vm.id)}
                    className={`w-full flex items-center justify-between gap-3 px-3 py-2 rounded-xl border text-left transition-colors ${
                      selected
                        ? 'bg-teal-500/15 border-teal-400/60 text-teal-200'
                        : 'bg-[#121212] border-[#2E2A23] text-[#B5AB99] hover:text-[#F4EDE1]'
                    }`}
                  >
                    <div className="flex items-center gap-3">
                      {getViewModeIcon(
                        vm.id,
                        `w-5 h-5 ${selected ? 'text-teal-300' : 'text-[#8C8375]'}`
                      )}
                      <div>
                        <div className="text-xs font-bold">{vm.label}</div>
                        <div className="text-[11px] opacity-75">{vm.amharicLabel}</div>
                      </div>
                    </div>
                    <span
                      className={`w-4 h-4 rounded-full border-2 flex items-center justify-center ${
                        selected ? 'border-teal-400' : 'border-[#6D6559]'
                      }`}
                    >
                      {selected && <span className="w-2 h-2 rounded-full bg-teal-400" />}
                    </span>
                  </button>
                );
              })}
            </div>

            {/* Sort By */}
            <div className="space-y-2 pt-2 border-t border-[#2E2A23]">
              <div className="text-xs font-bold text-teal-300">Sort by</div>
              <div className="grid grid-cols-2 gap-2 text-xs">
                {(['date', 'name', 'size', 'type'] as GlobalSortField[]).map((sf) => (
                  <button
                    key={sf}
                    type="button"
                    onClick={() =>
                      onChangeSort(sf, sf === 'date' || sf === 'size' ? 'desc' : 'asc')
                    }
                    className={`px-3 py-2 rounded-lg border font-semibold capitalize ${
                      config.sortField === sf
                        ? 'bg-teal-500/15 border-teal-400/60 text-teal-300'
                        : 'bg-[#121212] border-[#2E2A23] text-[#B5AB99]'
                    }`}
                  >
                    {sf}
                  </button>
                ))}
              </div>
              <div className="grid grid-cols-2 gap-2 text-xs">
                <button
                  type="button"
                  onClick={() => onChangeSort(config.sortField, 'desc')}
                  className={`px-3 py-1.5 rounded-lg border font-semibold ${
                    config.sortDir === 'desc'
                      ? 'bg-[#F2E8D5] text-[#141414] border-[#F2E8D5]'
                      : 'bg-[#121212] border-[#2E2A23] text-[#B5AB99]'
                  }`}
                >
                  Descending / Newest
                </button>
                <button
                  type="button"
                  onClick={() => onChangeSort(config.sortField, 'asc')}
                  className={`px-3 py-1.5 rounded-lg border font-semibold ${
                    config.sortDir === 'asc'
                      ? 'bg-[#F2E8D5] text-[#141414] border-[#F2E8D5]'
                      : 'bg-[#121212] border-[#2E2A23] text-[#B5AB99]'
                  }`}
                >
                  Ascending / Oldest
                </button>
              </div>
            </div>

            {/* Show Hidden Toggle */}
            <div className="pt-2 border-t border-[#2E2A23] flex items-center justify-between">
              <div>
                <div className="text-xs font-bold text-[#F4EDE1]">Show hidden files</div>
                <div className="text-[11px] text-[#9C9283]">
                  {hiddenCount > 0 ? `${hiddenCount} hidden item(s)` : 'Reveal hidden records'}
                </div>
              </div>
              <button
                type="button"
                onClick={onToggleShowHidden}
                className={`px-3 py-1.5 rounded-full text-xs font-bold transition-colors ${
                  config.showHidden ? 'bg-teal-500 text-[#0B1412]' : 'bg-[#2A2A2A] text-[#9C9283]'
                }`}
              >
                {config.showHidden ? 'ON' : 'OFF'}
              </button>
            </div>

            <button
              type="button"
              onClick={() => setSettingsOpen(false)}
              className="w-full py-2.5 rounded-xl bg-teal-500 hover:bg-teal-400 text-[#081210] text-xs font-bold"
            >
              Apply View
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

interface GlobalCollectionGridProps<T> {
  items: GlobalDisplayItem<T>[];
  viewMode: GlobalViewMode;
  hiddenIdSet: Set<string>;
  multiSelectActive?: boolean;
  selectedIds?: Set<string>;
  onToggleSelect?: (id: string) => void;
  onItemClick?: (item: GlobalDisplayItem<T>) => void;
  onToggleChecked?: (item: GlobalDisplayItem<T>) => void;
  onEdit?: (item: GlobalDisplayItem<T>) => void;
  onDelete?: (item: GlobalDisplayItem<T>) => void;
  onToggleHidden?: (item: GlobalDisplayItem<T>) => void;
  customActions?: (item: GlobalDisplayItem<T>) => React.ReactNode;
  emptyTitle?: string;
  emptySubtitle?: string;
}

export function GlobalCollectionGrid<T>({
  items,
  viewMode,
  hiddenIdSet,
  multiSelectActive = false,
  selectedIds = new Set(),
  onToggleSelect,
  onItemClick,
  onToggleChecked,
  onEdit,
  onDelete,
  onToggleHidden,
  customActions,
  emptyTitle = 'No items found',
  emptySubtitle = 'Add an item or adjust filters.',
}: GlobalCollectionGridProps<T>) {
  if (items.length === 0) {
    return (
      <div className="bg-[#1B1B1B] border border-[#38332C] rounded-2xl p-8 text-center space-y-1.5">
        <div className="text-sm font-bold text-[#F2E8D5]">{emptyTitle}</div>
        <div className="text-xs text-[#9C9283]">{emptySubtitle}</div>
      </div>
    );
  }

  const containerClass =
    viewMode === 'grid'
      ? 'grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3'
      : viewMode === 'small_thumbnail'
      ? 'grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-2.5'
      : viewMode === 'large_thumbnail'
      ? 'grid grid-cols-1 md:grid-cols-2 gap-4'
      : 'space-y-2';

  const isThumbGrid =
    viewMode === 'grid' || viewMode === 'small_thumbnail' || viewMode === 'large_thumbnail';

  return (
    <div className={containerClass}>
      {items.map((item, idx) => {
        const isSelected = selectedIds.has(item.id);
        const isHiddenItem = hiddenIdSet.has(item.id);

        const cardBorder = isSelected
          ? 'border-teal-400 bg-teal-950/20'
          : item.highlighted
          ? 'border-[#C8AA6E] bg-[#242018]'
          : isHiddenItem
          ? 'border-amber-500/40 bg-[#1B1914] opacity-85'
          : 'border-[#38332C] bg-[#191919] hover:border-[#C8AA6E]/45';

        const renderThumb = (sizeClass: string) => {
          if (item.mediaId) {
            return (
              <MediaPreview
                mediaId={item.mediaId}
                mediaType={item.mediaType ?? 'image'}
                mediaName={item.mediaName || item.title}
                className={`${sizeClass} bg-black`}
              />
            );
          }
          return (
            <div
              className={`${sizeClass} rounded-xl border border-[#38332C] bg-[#121212] flex items-center justify-center text-[#C8AA6E]`}
            >
              <FileText className="w-5 h-5 opacity-75" />
            </div>
          );
        };

        const actionBar = (
          <div className="flex items-center gap-1 shrink-0" onClick={(e) => e.stopPropagation()}>
            {customActions?.(item)}
            {onToggleHidden && (
              <button
                type="button"
                onClick={() => onToggleHidden(item)}
                title={isHiddenItem ? 'Unhide' : 'Hide'}
                className="p-1.5 rounded-lg hover:bg-[#242424] text-[#9C9283] hover:text-teal-300"
              >
                {isHiddenItem ? <Eye className="w-3.5 h-3.5" /> : <EyeOff className="w-3.5 h-3.5" />}
              </button>
            )}
            {onEdit && (
              <button
                type="button"
                onClick={() => onEdit(item)}
                title="Edit"
                className="p-1.5 rounded-lg hover:bg-[#242424] text-[#C8AA6E]"
              >
                <Edit3 className="w-3.5 h-3.5" />
              </button>
            )}
            {onDelete && (
              <button
                type="button"
                onClick={() => onDelete(item)}
                title="Delete"
                className="p-1.5 rounded-lg hover:bg-red-950/40 text-red-400"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
        );

        if (isThumbGrid) {
          const mediaBoxHeight =
            viewMode === 'large_thumbnail'
              ? 'w-full max-h-64'
              : viewMode === 'grid'
              ? 'w-full h-36'
              : 'w-full h-24';

          return (
            <div
              key={item.id}
              onClick={() => {
                if (multiSelectActive && onToggleSelect) onToggleSelect(item.id);
                else onItemClick?.(item);
              }}
              className={`rounded-xl border p-3 flex flex-col justify-between gap-2.5 transition-colors ${
                onItemClick || multiSelectActive ? 'cursor-pointer' : ''
              } ${cardBorder}`}
            >
              <div className="space-y-2">
                <div className="flex items-center justify-between gap-1.5">
                  <div className="flex items-center gap-1.5 min-w-0">
                    {multiSelectActive && onToggleSelect && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleSelect(item.id);
                        }}
                        className="text-teal-300 shrink-0"
                      >
                        {isSelected ? (
                          <CheckSquare className="w-4 h-4" />
                        ) : (
                          <Square className="w-4 h-4 text-[#6D6559]" />
                        )}
                      </button>
                    )}
                    {onToggleChecked && !multiSelectActive && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleChecked(item);
                        }}
                        className="text-[#C8AA6E] shrink-0"
                      >
                        {item.checked ? (
                          <CheckSquare className="w-4 h-4" />
                        ) : (
                          <Square className="w-4 h-4 text-[#6D6559]" />
                        )}
                      </button>
                    )}
                    <span className="text-[11px] font-mono-tabular text-[#C8AA6E] font-bold">
                      {idx + 1}.
                    </span>
                    {item.badgeText && (
                      <span className="px-1.5 py-0.5 rounded bg-[#25221B] border border-[#C8AA6E]/35 text-[10px] font-semibold text-[#C8AA6E] truncate">
                        {item.badgeText}
                      </span>
                    )}
                  </div>
                  {item.favorite && <Star className="w-3.5 h-3.5 text-[#C8AA6E] fill-[#C8AA6E]" />}
                </div>

                {item.mediaId && (
                  <div
                    className="rounded-lg bg-black/80 border border-[#2C2822] flex items-center justify-center overflow-hidden p-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <MediaPreview
                      mediaId={item.mediaId}
                      mediaType={item.mediaType ?? 'image'}
                      mediaName={item.mediaName || item.title}
                      className={mediaBoxHeight}
                    />
                  </div>
                )}

                <div>
                  <div
                    className={`font-bold text-[#F4EDE1] truncate ${
                      viewMode === 'small_thumbnail' ? 'text-xs' : 'text-sm'
                    } ${item.checked ? 'line-through text-[#8C8375]' : ''}`}
                  >
                    {item.title}
                  </div>
                  {viewMode !== 'small_thumbnail' && item.subtitle && (
                    <div className="text-xs text-[#B5AB99] mt-0.5 line-clamp-2">
                      {item.subtitle}
                    </div>
                  )}
                  {(item.dateLabel || item.sizeLabel) && viewMode !== 'small_thumbnail' && (
                    <div className="text-[11px] text-[#9C9283] mt-1 font-mono-tabular">
                      {[item.typeLabel, item.sizeLabel, item.dateLabel].filter(Boolean).join(' · ')}
                    </div>
                  )}
                </div>
              </div>

              <div className="flex items-center justify-between pt-2 border-t border-[#2E2A23]">
                <span className="text-[10px] text-[#8C8375] truncate">
                  {viewMode === 'small_thumbnail' ? item.sizeLabel || item.typeLabel || '' : ''}
                </span>
                {actionBar}
              </div>
            </div>
          );
        }

        // List View or Detailed List View
        return (
          <div
            key={item.id}
            onClick={() => {
              if (multiSelectActive && onToggleSelect) onToggleSelect(item.id);
              else onItemClick?.(item);
            }}
            className={`rounded-xl border p-3.5 flex flex-wrap items-center justify-between gap-3 transition-colors ${
              onItemClick || multiSelectActive ? 'cursor-pointer' : ''
            } ${cardBorder}`}
          >
            <div className="flex items-center gap-3 min-w-0 flex-1">
              {multiSelectActive && onToggleSelect && (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onToggleSelect(item.id);
                  }}
                  className="text-teal-300 shrink-0"
                >
                  {isSelected ? (
                    <CheckSquare className="w-5 h-5" />
                  ) : (
                    <Square className="w-5 h-5 text-[#6D6559]" />
                  )}
                </button>
              )}

              {onToggleChecked && (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onToggleChecked(item);
                  }}
                  className="p-1 text-[#C8AA6E] min-w-[36px] min-h-[36px] flex items-center justify-center shrink-0"
                >
                  {item.checked ? (
                    <CheckSquare className="w-5 h-5" />
                  ) : (
                    <Square className="w-5 h-5 text-[#6D6559]" />
                  )}
                </button>
              )}

              <span className="w-6 text-xs font-mono-tabular font-bold text-[#C8AA6E] shrink-0">
                {idx + 1}.
              </span>

              {(item.mediaId || viewMode === 'detailed_list') && (
                <div onClick={(e) => e.stopPropagation()} className="shrink-0">
                  {renderThumb(viewMode === 'detailed_list' ? 'w-16 h-16' : 'w-12 h-12')}
                </div>
              )}

              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span
                    className={`text-sm font-bold truncate ${
                      item.checked ? 'text-[#8C8375] line-through' : 'text-[#F4EDE1]'
                    }`}
                  >
                    {item.title}
                  </span>
                  {item.badgeText && (
                    <span className="px-2 py-0.5 rounded bg-[#25221B] border border-[#C8AA6E]/35 text-[10px] font-semibold text-[#C8AA6E]">
                      {item.badgeText}
                    </span>
                  )}
                  {item.favorite && <Star className="w-3.5 h-3.5 text-[#C8AA6E] fill-[#C8AA6E]" />}
                </div>

                {item.subtitle && (
                  <div className="text-xs text-[#B5AB99] mt-0.5 truncate">{item.subtitle}</div>
                )}

                {viewMode === 'detailed_list' && (
                  <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] font-mono-tabular text-[#9C9283] mt-1">
                    {item.typeLabel && <span>Type: {item.typeLabel}</span>}
                    {item.sizeLabel && <span>Size: {item.sizeLabel}</span>}
                    {item.dateLabel && <span>Date: {item.dateLabel}</span>}
                    {item.metadata?.map((m, mi) => (
                      <span key={mi}>{m}</span>
                    ))}
                  </div>
                )}
              </div>
            </div>

            {actionBar}
          </div>
        );
      })}
    </div>
  );
}
