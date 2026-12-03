import { useState } from 'react';
import { authoringApi } from './authoringApi';
import type { DraftGenerationResponse, QuestionItem, QuestionType } from '../../shared/types/models';
import toast from 'react-hot-toast';
import { Sparkles, FileUp, X, CheckCircle2, AlertCircle, Check } from 'lucide-react';

interface DraftGeneratorModalProps {
  isOpen: boolean;
  onClose: () => void;
  onAcceptDrafts: (questions: QuestionItem[]) => void;
}

const ALL_TYPES: { key: QuestionType; label: string }[] = [
  { key: 'MCQ', label: 'MCQ' },
  { key: 'TRUE_FALSE', label: 'True / False' },
  { key: 'TEXT_ANSWER', label: 'Text Answer' },
  { key: 'POLL', label: 'Poll' },
];

export const DraftGeneratorModal = ({ isOpen, onClose, onAcceptDrafts }: DraftGeneratorModalProps) => {
  const [mode, setMode] = useState<'TOPIC' | 'PDF'>('TOPIC');
  const [topic, setTopic] = useState('');
  const [pdfFile, setPdfFile] = useState<File | null>(null);
  const [count, setCount] = useState(4);
  const [selectedTypes, setSelectedTypes] = useState<QuestionType[]>(['MCQ', 'TRUE_FALSE', 'TEXT_ANSWER', 'POLL']);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<DraftGenerationResponse | null>(null);
  const [checkedIndices, setCheckedIndices] = useState<Set<number>>(new Set());

  if (!isOpen) return null;

  const toggleType = (t: QuestionType) => {
    setSelectedTypes((prev) =>
      prev.includes(t) ? (prev.length > 1 ? prev.filter((x) => x !== t) : prev) : [...prev, t]
    );
  };

  const handleGenerate = async () => {
    setLoading(true);
    try {
      const res =
        mode === 'TOPIC'
          ? await authoringApi.generateDraftsFromTopic(topic, count, selectedTypes)
          : await authoringApi.generateDraftsFromPdf(pdfFile!, count, selectedTypes);
      setResult(res);
      setCheckedIndices(new Set(res.drafts.map((_, i) => i)));
      if (res.validation.valid) {
        toast.success(`Generated & validated ${res.drafts.length} drafts (${res.source})`);
      } else {
        toast('Drafts generated with validation notes — review before adding', { icon: '⚠️' });
      }
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Draft generation failed');
    } finally {
      setLoading(false);
    }
  };

  const toggleDraft = (idx: number) => {
    setCheckedIndices((prev) => {
      const next = new Set(prev);
      if (next.has(idx)) next.delete(idx);
      else next.add(idx);
      return next;
    });
  };

  const acceptSelected = () => {
    if (!result) return;
    const chosen = result.drafts.filter((_, idx) => checkedIndices.has(idx));
    onAcceptDrafts(chosen);
    setResult(null);
    setTopic('');
    setPdfFile(null);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4 backdrop-blur-sm">
      <div className="flex max-h-[90vh] w-full max-w-3xl flex-col overflow-hidden rounded-2xl bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div className="flex items-center gap-2">
            <Sparkles className="h-5 w-5 text-indigo-600" />
            <h2 className="text-lg font-bold text-slate-900">Generate &amp; Validate Draft Questions</h2>
          </div>
          <button onClick={onClose} className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600">
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="overflow-y-auto p-6 space-y-5">
          <div className="flex gap-2 rounded-xl bg-slate-100 p-1">
            <button
              type="button"
              onClick={() => setMode('TOPIC')}
              className={`flex-1 rounded-lg py-2 text-sm font-semibold transition ${
                mode === 'TOPIC' ? 'bg-white text-indigo-700 shadow-sm' : 'text-slate-600'
              }`}
            >
              From Topic
            </button>
            <button
              type="button"
              onClick={() => setMode('PDF')}
              className={`flex-1 rounded-lg py-2 text-sm font-semibold transition ${
                mode === 'PDF' ? 'bg-white text-indigo-700 shadow-sm' : 'text-slate-600'
              }`}
            >
              From Uploaded PDF (PDFBox)
            </button>
          </div>

          {mode === 'TOPIC' ? (
            <div>
              <label className="block text-sm font-medium text-slate-700">Classroom Topic</label>
              <input
                type="text"
                value={topic}
                onChange={(e) => setTopic(e.target.value)}
                placeholder="e.g. Operating Systems, Photosynthesis, REST APIs"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          ) : (
            <div>
              <label className="block text-sm font-medium text-slate-700">Upload Lecture / Notes PDF</label>
              <label className="mt-1 flex cursor-pointer items-center justify-center gap-3 rounded-xl border-2 border-dashed border-slate-300 bg-slate-50 p-5 hover:border-indigo-400">
                <FileUp className="h-6 w-6 text-indigo-600" />
                <span className="text-sm font-medium text-slate-700">
                  {pdfFile ? `${pdfFile.name} (${Math.round(pdfFile.size / 1024)} KB)` : 'Choose a .pdf file (up to 15 MB)'}
                </span>
                <input
                  type="file"
                  accept="application/pdf,.pdf"
                  className="hidden"
                  onChange={(e) => setPdfFile(e.target.files?.[0] || null)}
                />
              </label>
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <span className="block text-xs font-semibold uppercase tracking-wider text-slate-500">Question Types</span>
              <div className="mt-1.5 flex flex-wrap gap-1.5">
                {ALL_TYPES.map((t) => (
                  <button
                    key={t.key}
                    type="button"
                    onClick={() => toggleType(t.key)}
                    className={`rounded-lg border px-2.5 py-1 text-xs font-semibold ${
                      selectedTypes.includes(t.key)
                        ? 'border-indigo-600 bg-indigo-50 text-indigo-700'
                        : 'border-slate-200 text-slate-500'
                    }`}
                  >
                    {t.label}
                  </button>
                ))}
              </div>
            </div>

            <div>
              <span className="block text-xs font-semibold uppercase tracking-wider text-slate-500">Count</span>
              <select
                value={count}
                onChange={(e) => setCount(Number(e.target.value))}
                className="mt-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              >
                {[3, 4, 5, 8, 10].map((n) => (
                  <option key={n} value={n}>
                    {n} questions
                  </option>
                ))}
              </select>
            </div>
          </div>

          <button
            type="button"
            onClick={handleGenerate}
            disabled={loading || (mode === 'TOPIC' ? !topic.trim() : !pdfFile)}
            className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            {loading ? 'Extracting & Generating Drafts...' : 'Generate Draft Questions'}
          </button>

          {result && (
            <div className="space-y-3 border-t border-slate-200 pt-4">
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-slate-50 p-3 text-xs">
                <span className="text-slate-600">{result.extractedSummary}</span>
                {result.validation.valid ? (
                  <span className="inline-flex items-center gap-1 font-semibold text-emerald-700">
                    <CheckCircle2 className="h-4 w-4" /> All {result.drafts.length} drafts validated
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1 font-semibold text-amber-700">
                    <AlertCircle className="h-4 w-4" /> {result.validation.errors.length} validation issue(s)
                  </span>
                )}
              </div>

              <div className="space-y-2.5">
                {result.drafts.map((d, idx) => (
                  <div
                    key={idx}
                    onClick={() => toggleDraft(idx)}
                    className={`cursor-pointer rounded-xl border p-3.5 transition ${
                      checkedIndices.has(idx) ? 'border-indigo-500 bg-indigo-50/40' : 'border-slate-200'
                    }`}
                  >
                    <div className="flex items-start gap-3">
                      <input
                        type="checkbox"
                        checked={checkedIndices.has(idx)}
                        onChange={() => {}}
                        className="mt-1 h-4 w-4 rounded text-indigo-600"
                      />
                      <div className="flex-1">
                        <div className="flex items-center gap-2">
                          <span className="rounded bg-indigo-100 px-2 py-0.5 text-[11px] font-bold text-indigo-700">
                            {d.type}
                          </span>
                          <span className="text-xs text-slate-500">
                            {d.timeLimitSeconds}s · {d.points} pts
                          </span>
                        </div>
                        <p className="mt-1 text-sm font-semibold text-slate-900">{d.text}</p>
                        {d.type === 'TEXT_ANSWER' && (
                          <p className="mt-1 text-xs text-emerald-700">
                            Accepted: <code>{d.acceptedAnswers}</code>
                          </p>
                        )}
                        {d.options && d.options.length > 0 && (
                          <div className="mt-2 grid gap-1 sm:grid-cols-2">
                            {d.options.map((o, oi) => (
                              <div
                                key={oi}
                                className={`flex items-center gap-1.5 rounded px-2 py-1 text-xs ${
                                  o.isCorrect ? 'bg-emerald-50 font-semibold text-emerald-800' : 'text-slate-600'
                                }`}
                              >
                                {o.isCorrect && <Check className="h-3.5 w-3.5 text-emerald-600" />}
                                <span>{o.text}</span>
                              </div>
                            ))}
                          </div>
                        )}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        {result && (
          <div className="flex items-center justify-between border-t border-slate-200 px-6 py-4">
            <span className="text-xs text-slate-500">
              {checkedIndices.size} of {result.drafts.length} selected
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={onClose}
                className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={checkedIndices.size === 0}
                onClick={acceptSelected}
                className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                Add {checkedIndices.size} to Quiz
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
