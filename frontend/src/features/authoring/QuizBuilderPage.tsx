import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { authoringApi } from './authoringApi';
import { DraftGeneratorModal } from './DraftGeneratorModal';
import { Navbar } from '../../shared/components/Navbar';
import type { QuestionItem, QuestionType, ValidationResult } from '../../shared/types/models';
import toast from 'react-hot-toast';
import {
  Plus,
  Trash2,
  Save,
  Sparkles,
  CheckCircle2,
  AlertTriangle,
  ArrowLeft,
  Rocket,
} from 'lucide-react';

const makeDefaultQuestion = (type: QuestionType, orderIndex: number): QuestionItem => {
  if (type === 'TRUE_FALSE') {
    return {
      type,
      text: '',
      timeLimitSeconds: 15,
      points: 100,
      speedBonusEnabled: true,
      orderIndex,
      options: [
        { text: 'True', isCorrect: true, orderIndex: 0 },
        { text: 'False', isCorrect: false, orderIndex: 1 },
      ],
    };
  }
  if (type === 'TEXT_ANSWER') {
    return {
      type,
      text: '',
      acceptedAnswers: '',
      timeLimitSeconds: 25,
      points: 150,
      speedBonusEnabled: true,
      orderIndex,
      options: [],
    };
  }
  if (type === 'POLL') {
    return {
      type,
      text: '',
      timeLimitSeconds: 15,
      points: 0,
      speedBonusEnabled: false,
      orderIndex,
      options: [
        { text: '', isCorrect: false, orderIndex: 0 },
        { text: '', isCorrect: false, orderIndex: 1 },
        { text: '', isCorrect: false, orderIndex: 2 },
      ],
    };
  }
  return {
    type: 'MCQ',
    text: '',
    timeLimitSeconds: 20,
    points: 100,
    speedBonusEnabled: true,
    orderIndex,
    options: [
      { text: '', isCorrect: true, orderIndex: 0 },
      { text: '', isCorrect: false, orderIndex: 1 },
      { text: '', isCorrect: false, orderIndex: 2 },
      { text: '', isCorrect: false, orderIndex: 3 },
    ],
  };
};

export const QuizBuilderPage = () => {
  const { id } = useParams<{ id: string }>();
  const isEdit = Boolean(id);
  const navigate = useNavigate();

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState('General');
  const [questions, setQuestions] = useState<QuestionItem[]>([makeDefaultQuestion('MCQ', 0)]);
  const [validation, setValidation] = useState<ValidationResult | null>(null);
  const [draftModalOpen, setDraftModalOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [loading, setLoading] = useState(isEdit);

  useEffect(() => {
    if (!id) return;
    authoringApi
      .getQuiz(id)
      .then((q) => {
        setTitle(q.title);
        setDescription(q.description || '');
        setCategory(q.category || 'General');
        setQuestions(q.questions.length ? q.questions : [makeDefaultQuestion('MCQ', 0)]);
      })
      .catch(() => {
        toast.error('Could not load quiz');
        navigate('/host/dashboard');
      })
      .finally(() => setLoading(false));
  }, [id, navigate]);

  const updateQuestion = (index: number, patch: Partial<QuestionItem>) => {
    setValidation(null);
    setQuestions((prev) => prev.map((q, i) => (i === index ? { ...q, ...patch } : q)));
  };

  const changeQuestionType = (index: number, newType: QuestionType) => {
    const current = questions[index];
    const fresh = makeDefaultQuestion(newType, index);
    fresh.text = current.text;
    fresh.explanation = current.explanation;
    updateQuestion(index, fresh);
  };

  const updateOption = (qIdx: number, oIdx: number, text: string) => {
    setValidation(null);
    setQuestions((prev) =>
      prev.map((q, i) => {
        if (i !== qIdx) return q;
        const options = q.options.map((o, j) => (j === oIdx ? { ...o, text } : o));
        return { ...q, options };
      })
    );
  };

  const setCorrectOption = (qIdx: number, oIdx: number) => {
    setValidation(null);
    setQuestions((prev) =>
      prev.map((q, i) => {
        if (i !== qIdx) return q;
        const options = q.options.map((o, j) => ({
          ...o,
          isCorrect: q.type === 'TRUE_FALSE' ? j === oIdx : j === oIdx ? !o.isCorrect : o.isCorrect,
        }));
        return { ...q, options };
      })
    );
  };

  const addOption = (qIdx: number) => {
    setQuestions((prev) =>
      prev.map((q, i) => {
        if (i !== qIdx || q.options.length >= 6) return q;
        return {
          ...q,
          options: [...q.options, { text: '', isCorrect: false, orderIndex: q.options.length }],
        };
      })
    );
  };

  const handleValidate = async (): Promise<ValidationResult | null> => {
    try {
      const res = await authoringApi.validatePayload({ title, description, category, questions });
      setValidation(res);
      if (res.valid) {
        toast.success('Validation passed! Ready to publish & host.');
      } else {
        toast.error(`Found ${res.errors.length} validation error(s).`);
      }
      return res;
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Validation failed');
      return null;
    }
  };

  const handleSave = async (publish: boolean) => {
    if (!title.trim()) {
      toast.error('Please enter a quiz title');
      return;
    }
    const normalizedQuestions = questions.map((q, idx) => ({ ...q, orderIndex: idx }));
    setSaving(true);
    try {
      if (publish) {
        const val = await authoringApi.validatePayload({
          title,
          description,
          category,
          questions: normalizedQuestions,
        });
        setValidation(val);
        if (!val.valid) {
          toast.error('Fix validation errors before publishing.');
          setSaving(false);
          return;
        }
      }

      const saved = isEdit
        ? await authoringApi.updateQuiz(id!, { title, description, category, questions: normalizedQuestions })
        : await authoringApi.createQuiz({ title, description, category, questions: normalizedQuestions });

      if (publish) {
        await authoringApi.publishQuiz(saved.id);
        toast.success('Quiz validated & published!');
      } else {
        toast.success('Quiz saved!');
      }
      navigate('/host/dashboard');
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Failed to save quiz');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <div className="p-12 text-center text-slate-600">Loading quiz...</div>;
  }

  return (
    <div className="min-h-screen bg-slate-50 pb-16">
      <Navbar />
      <main className="mx-auto max-w-5xl px-4 py-8">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <button
              onClick={() => navigate('/host/dashboard')}
              className="rounded-xl border border-slate-200 bg-white p-2 text-slate-600 hover:bg-slate-100"
            >
              <ArrowLeft className="h-4 w-4" />
            </button>
            <div>
              <h1 className="text-2xl font-extrabold text-slate-900">
                {isEdit ? 'Edit Quiz' : 'Create Live Quiz'}
              </h1>
              <p className="text-xs text-slate-500">MCQ · True/False · Text Answer · Poll</p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setDraftModalOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2 text-sm font-semibold text-indigo-700 hover:bg-indigo-100"
            >
              <Sparkles className="h-4 w-4" /> Generate from Topic / PDF
            </button>
            <button
              type="button"
              onClick={handleValidate}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
            >
              <CheckCircle2 className="h-4 w-4 text-emerald-600" /> Validate
            </button>
            <button
              type="button"
              disabled={saving}
              onClick={() => handleSave(false)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
            >
              <Save className="h-4 w-4" /> Save Draft
            </button>
            <button
              type="button"
              disabled={saving}
              onClick={() => handleSave(true)}
              className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              <Rocket className="h-4 w-4" /> Validate &amp; Publish
            </button>
          </div>
        </div>

        {validation && (
          <div
            className={`mt-5 rounded-2xl border p-4 ${
              validation.valid
                ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
                : 'border-rose-200 bg-rose-50 text-rose-900'
            }`}
          >
            <div className="flex items-center gap-2 font-bold text-sm">
              {validation.valid ? <CheckCircle2 className="h-5 w-5" /> : <AlertTriangle className="h-5 w-5" />}
              {validation.valid
                ? `All ${validation.totalQuestions} question(s) passed validation!`
                : `${validation.errors.length} validation issue(s) found`}
            </div>
            {validation.errors.length > 0 && (
              <ul className="mt-2 list-disc pl-5 text-xs space-y-1">
                {validation.errors.map((err, i) => (
                  <li key={i}>
                    {err.questionIndex >= 0 ? `Q${err.questionIndex + 1}: ` : ''}
                    {err.message}
                  </li>
                ))}
              </ul>
            )}
            {validation.warnings.length > 0 && (
              <ul className="mt-2 list-disc pl-5 text-xs text-amber-800 space-y-1">
                {validation.warnings.map((w, i) => (
                  <li key={i}>
                    Warning Q{w.questionIndex + 1}: {w.message}
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}

        <div className="mt-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <div className="sm:col-span-2">
              <label className="block text-sm font-medium text-slate-700">Quiz Title *</label>
              <input
                type="text"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g. Week 4: Distributed Systems Check-in"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">Category</label>
              <input
                type="text"
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                placeholder="Computer Science"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">Description</label>
            <input
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Short summary for students and archive"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
        </div>

        <div className="mt-6 space-y-4">
          {questions.map((q, qIdx) => (
            <div key={qIdx} className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  <span className="flex h-7 w-7 items-center justify-center rounded-lg bg-indigo-600 text-xs font-bold text-white">
                    {qIdx + 1}
                  </span>
                  <select
                    value={q.type}
                    onChange={(e) => changeQuestionType(qIdx, e.target.value as QuestionType)}
                    className="rounded-lg border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs font-bold text-slate-800"
                  >
                    <option value="MCQ">Multiple Choice (MCQ)</option>
                    <option value="TRUE_FALSE">True / False</option>
                    <option value="TEXT_ANSWER">Text Answer</option>
                    <option value="POLL">Live Poll (Ungraded)</option>
                  </select>
                </div>

                <div className="flex items-center gap-3">
                  <label className="flex items-center gap-1.5 text-xs text-slate-600">
                    Timer (s)
                    <input
                      type="number"
                      min={5}
                      max={300}
                      value={q.timeLimitSeconds}
                      onChange={(e) => updateQuestion(qIdx, { timeLimitSeconds: Number(e.target.value) })}
                      className="w-16 rounded-lg border border-slate-300 px-2 py-1 text-xs"
                    />
                  </label>
                  {q.type !== 'POLL' && (
                    <label className="flex items-center gap-1.5 text-xs text-slate-600">
                      Points
                      <input
                        type="number"
                        min={0}
                        max={2000}
                        step={50}
                        value={q.points}
                        onChange={(e) => updateQuestion(qIdx, { points: Number(e.target.value) })}
                        className="w-20 rounded-lg border border-slate-300 px-2 py-1 text-xs"
                      />
                    </label>
                  )}
                  <button
                    type="button"
                    disabled={questions.length <= 1}
                    onClick={() => setQuestions((prev) => prev.filter((_, i) => i !== qIdx))}
                    className="rounded-lg p-1.5 text-rose-600 hover:bg-rose-50 disabled:opacity-30"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>

              <textarea
                rows={2}
                value={q.text}
                onChange={(e) => updateQuestion(qIdx, { text: e.target.value })}
                placeholder="Enter your question prompt..."
                className="mt-4 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-medium focus:border-indigo-500 focus:outline-none"
              />

              {q.type === 'TEXT_ANSWER' ? (
                <div className="mt-4">
                  <label className="block text-xs font-semibold text-slate-700">
                    Accepted Answers (case-insensitive, separate variants with <code className="bg-slate-100 px-1">|</code>)
                  </label>
                  <input
                    type="text"
                    value={q.acceptedAnswers || ''}
                    onChange={(e) => updateQuestion(qIdx, { acceptedAnswers: e.target.value })}
                    placeholder="e.g. 201|201 created|created"
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
              ) : (
                <div className="mt-4 space-y-2">
                  <div className="grid gap-2.5 sm:grid-cols-2">
                    {q.options.map((opt, oIdx) => (
                      <div
                        key={oIdx}
                        className={`flex items-center gap-2 rounded-xl border p-2 ${
                          q.type !== 'POLL' && opt.isCorrect
                            ? 'border-emerald-400 bg-emerald-50/50'
                            : 'border-slate-200'
                        }`}
                      >
                        {q.type !== 'POLL' && (
                          <input
                            type={q.type === 'TRUE_FALSE' ? 'radio' : 'checkbox'}
                            name={`correct-${qIdx}`}
                            checked={opt.isCorrect}
                            onChange={() => setCorrectOption(qIdx, oIdx)}
                            title="Mark as correct answer"
                            className="h-4 w-4 accent-emerald-600"
                          />
                        )}
                        <input
                          type="text"
                          value={opt.text}
                          readOnly={q.type === 'TRUE_FALSE'}
                          onChange={(e) => updateOption(qIdx, oIdx, e.target.value)}
                          placeholder={`Option ${oIdx + 1}`}
                          className="flex-1 bg-transparent text-sm focus:outline-none"
                        />
                      </div>
                    ))}
                  </div>
                  {(q.type === 'MCQ' || q.type === 'POLL') && q.options.length < 6 && (
                    <button
                      type="button"
                      onClick={() => addOption(qIdx)}
                      className="text-xs font-semibold text-indigo-600 hover:underline"
                    >
                      + Add Option
                    </button>
                  )}
                </div>
              )}

              <input
                type="text"
                value={q.explanation || ''}
                onChange={(e) => updateQuestion(qIdx, { explanation: e.target.value })}
                placeholder="Optional explanation shown during reveal phase..."
                className="mt-3 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs text-slate-700"
              />
            </div>
          ))}
        </div>

        <div className="mt-5 flex flex-wrap gap-2">
          {(['MCQ', 'TRUE_FALSE', 'TEXT_ANSWER', 'POLL'] as QuestionType[]).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setQuestions((prev) => [...prev, makeDefaultQuestion(t, prev.length)])}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              <Plus className="h-3.5 w-3.5 text-indigo-600" /> Add {t.replace('_', '/')}
            </button>
          ))}
        </div>
      </main>

      <DraftGeneratorModal
        isOpen={draftModalOpen}
        onClose={() => setDraftModalOpen(false)}
        onAcceptDrafts={(drafts) => {
          setQuestions((prev) => [...prev, ...drafts]);
          setValidation(null);
          toast.success(`Added ${drafts.length} draft question(s)`);
        }}
      />
    </div>
  );
};
