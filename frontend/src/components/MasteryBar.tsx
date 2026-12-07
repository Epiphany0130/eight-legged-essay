import { MASTERY_META, type MasteryStatus } from '../types';

const ORDER: MasteryStatus[] = ['UNPRACTICED', 'UNKNOWN', 'VAGUE', 'MASTERED'];

interface Props {
  status: MasteryStatus;
  saving?: boolean;
  onChange: (status: MasteryStatus) => void;
}

export function MasteryBar({ status, saving, onChange }: Props) {
  return (
    <div className="flex flex-wrap items-center gap-1.5">
      <span className="text-xs text-slate-500 mr-1">掌握度：</span>
      {ORDER.map((s) => {
        const meta = MASTERY_META[s];
        const active = status === s;
        return (
          <button
            key={s}
            type="button"
            disabled={saving}
            onClick={() => onChange(s)}
            className={`rounded-full border px-3 py-1 text-xs font-medium transition-all ${
              active ? meta.activeBtn : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
            }`}
          >
            {meta.label}
          </button>
        );
      })}
    </div>
  );
}
