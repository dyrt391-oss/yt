import React, { useMemo, useState } from 'react';
import { CalendarDays } from 'lucide-react';
import {
  ETHIOPIC_MONTHS,
  ethiopianToGregorian,
  formatIsoToGregorianDisplay,
  getEthiopianMonthLength,
  isoDateToEthiopian,
  toLocalIsoDate,
} from '../utils/ethiopianCalendar';

interface EthiopianDatePickerProps {
  valueIso: string; // canonical YYYY-MM-DD (or empty string)
  onChangeIso: (nextIso: string) => void;
  label?: string;
  compact?: boolean;
}

export function EthiopianDatePicker({
  valueIso,
  onChangeIso,
  label,
  compact = false,
}: EthiopianDatePickerProps) {
  const [calendarMode, setCalendarMode] = useState<'ethiopian' | 'gregorian'>('ethiopian');

  const safeIso = valueIso && /^\d{4}-\d{2}-\d{2}$/.test(valueIso) ? valueIso : toLocalIsoDate(new Date());
  const ethDate = useMemo(() => isoDateToEthiopian(safeIso), [safeIso]);

  const maxEthDay = ethDate ? getEthiopianMonthLength(ethDate.year, ethDate.month) : 30;

  const handleEthChange = (year: number, month: number, day: number) => {
    const safeYear = Math.max(1900, Math.min(2200, year));
    const safeMonth = Math.max(1, Math.min(13, month));
    const maxD = getEthiopianMonthLength(safeYear, safeMonth);
    const safeDay = Math.max(1, Math.min(maxD, day));
    const greg = ethiopianToGregorian(safeYear, safeMonth, safeDay);
    onChangeIso(greg.isoDate);
  };

  return (
    <div className="space-y-1.5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        {label && <span className="text-xs font-semibold text-[#C8AA6E]">{label}</span>}
        <div className="inline-flex rounded-lg bg-[#121212] border border-[#38332C] p-0.5 text-[11px]">
          <button
            type="button"
            onClick={() => setCalendarMode('ethiopian')}
            className={`px-2 py-0.5 rounded-md font-semibold transition-colors ${
              calendarMode === 'ethiopian'
                ? 'bg-[#C8AA6E] text-[#141414]'
                : 'text-[#B5AB99] hover:text-[#F4EDE1]'
            }`}
          >
            Ethiopian
          </button>
          <button
            type="button"
            onClick={() => setCalendarMode('gregorian')}
            className={`px-2 py-0.5 rounded-md font-semibold transition-colors ${
              calendarMode === 'gregorian'
                ? 'bg-[#C8AA6E] text-[#141414]'
                : 'text-[#B5AB99] hover:text-[#F4EDE1]'
            }`}
          >
            Gregorian
          </button>
        </div>
      </div>

      {calendarMode === 'gregorian' ? (
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative flex-1 min-w-[160px]">
            <input
              type="date"
              value={valueIso}
              onChange={(e) => onChangeIso(e.target.value)}
              className="w-full rounded-xl bg-[#141414] border border-[#38332C] focus:border-[#C8AA6E] text-[#F4EDE1] px-3 py-2 text-xs font-mono-tabular focus:outline-none min-h-[40px]"
            />
          </div>
          {valueIso && ethDate && (
            <span className="text-[11px] font-mono-tabular text-[#C8AA6E] bg-[#1A1814] border border-[#C8AA6E]/30 px-2.5 py-1.5 rounded-lg">
              Eth: {ethDate.formattedNumeric} ({ethDate.monthNameAmharic})
            </span>
          )}
        </div>
      ) : (
        <div className="space-y-1.5">
          {ethDate && (
            <div className={`grid ${compact ? 'grid-cols-3 gap-1.5' : 'grid-cols-3 gap-2'}`}>
              <select
                value={ethDate.day}
                onChange={(e) =>
                  handleEthChange(ethDate.year, ethDate.month, Number(e.target.value))
                }
                aria-label="Ethiopian Day"
                className="rounded-xl bg-[#141414] border border-[#38332C] focus:border-[#C8AA6E] text-[#F4EDE1] px-2 py-2 text-xs font-mono-tabular focus:outline-none min-h-[40px]"
              >
                {Array.from({ length: maxEthDay }, (_, i) => i + 1).map((d) => (
                  <option key={d} value={d}>
                    ቀን {d}
                  </option>
                ))}
              </select>

              <select
                value={ethDate.month}
                onChange={(e) =>
                  handleEthChange(ethDate.year, Number(e.target.value), ethDate.day)
                }
                aria-label="Ethiopian Month"
                className="rounded-xl bg-[#141414] border border-[#38332C] focus:border-[#C8AA6E] text-[#F4EDE1] px-2 py-2 text-xs focus:outline-none min-h-[40px]"
              >
                {ETHIOPIC_MONTHS.map((m) => (
                  <option key={m.index} value={m.index}>
                    {m.index}. {m.amharic}
                  </option>
                ))}
              </select>

              <input
                type="number"
                value={ethDate.year}
                min={1900}
                max={2200}
                onChange={(e) => {
                  const y = Number(e.target.value);
                  if (Number.isFinite(y) && y >= 1900 && y <= 2200) {
                    handleEthChange(y, ethDate.month, ethDate.day);
                  }
                }}
                aria-label="Ethiopian Year"
                className="rounded-xl bg-[#141414] border border-[#38332C] focus:border-[#C8AA6E] text-[#F4EDE1] px-2.5 py-2 text-xs font-mono-tabular focus:outline-none min-h-[40px]"
              />
            </div>
          )}
          <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-[#B5AB99]">
            <span className="inline-flex items-center gap-1 font-mono-tabular text-[#C8AA6E]">
              <CalendarDays className="w-3.5 h-3.5" />
              <span>{ethDate ? ethDate.formattedLongAmharic : 'Pick Date'}</span>
            </span>
            <span className="font-mono-tabular">
              Greg: {valueIso ? formatIsoToGregorianDisplay(valueIso) : 'Not set'}
            </span>
          </div>
        </div>
      )}
    </div>
  );
}
