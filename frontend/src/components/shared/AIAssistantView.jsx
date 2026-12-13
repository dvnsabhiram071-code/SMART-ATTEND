import React, { useEffect, useState } from 'react';
import { Sparkles, Send, Bot, CheckCircle2, RefreshCw } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Skeleton } from '../ui/UI';
import { useToast } from '../../context/ToastContext';

const SUGGESTIONS_BY_ROLE = {
  admin: [
    'Which department currently has the lowest attendance percentage?',
    'Summarize students below the 75% attendance threshold and recommend actions.',
    'Explain our recent daily attendance trend across the university.',
  ],
  faculty: [
    'Give me a summary of my assigned classes and average attendance.',
    'How many pending classes do I have today and how are my recent sessions performing?',
    'Which section needs closer attendance follow-up?',
  ],
  student: [
    'What is my overall attendance and how many classes must I attend to reach 75%?',
    'Which subject has my lowest attendance?',
    'Show my monthly attendance summary and improvement plan.',
  ],
};

export function AIAssistantView({ roleTheme = 'admin', title = 'AI Attendance Assistant', subtitle }) {
  const [insights, setInsights] = useState(null);
  const [loadingInsights, setLoadingInsights] = useState(true);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [asking, setAsking] = useState(false);
  const { addToast } = useToast();

  const loadInsights = async () => {
    setLoadingInsights(true);
    try {
      const res = await api.get('/ai/attendance-insights');
      setInsights(res.data);
    } catch (err) {
      addToast(err.response?.data?.message || 'Unable to load AI insights', 'error');
    } finally {
      setLoadingInsights(false);
    }
  };

  useEffect(() => {
    loadInsights();
  }, []);

  const askQuestion = async (qText) => {
    const q = (qText ?? input).trim();
    if (!q) return;
    setMessages((prev) => [...prev, { role: 'user', text: q }]);
    if (!qText) setInput('');
    setAsking(true);
    try {
      const res = await api.post('/ai/ask', { question: q, contextScope: roleTheme });
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          text: res.data.answer,
          liveGroq: res.data.liveGroqResponse,
          model: res.data.modelUsed,
        },
      ]);
    } catch (err) {
      addToast(err.response?.data?.message || 'AI request failed', 'error');
    } finally {
      setAsking(false);
    }
  };

  const prompts = SUGGESTIONS_BY_ROLE[roleTheme] || SUGGESTIONS_BY_ROLE.admin;

  return (
    <div className="space-y-6">
      <PageHeader
        title={title}
        subtitle={subtitle || 'Powered by Groq LLM on Java backend using verified real-time attendance metrics'}
        actions={
          <Button variant="secondary" onClick={loadInsights} loading={loadingInsights}>
            <RefreshCw className="h-4 w-4" /> Refresh Insights
          </Button>
        }
      />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Verified Executive Insights */}
        <Card className="p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <div className="h-9 w-9 rounded-xl bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 flex items-center justify-center">
                <Sparkles className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-bold">Verified Insights</h3>
                <p className="text-[11px] text-slate-500">Official backend figures</p>
              </div>
            </div>
            {insights && (
              <Badge variant={insights.liveGroqResponse ? 'emerald' : 'blue'}>
                {insights.liveGroqResponse ? 'Groq AI Live' : 'Verified Engine'}
              </Badge>
            )}
          </div>

          {loadingInsights ? (
            <div className="space-y-2.5">
              <Skeleton className="h-16" />
              <Skeleton className="h-8" />
              <Skeleton className="h-8" />
            </div>
          ) : insights ? (
            <div className="space-y-4">
              <p className="text-xs leading-relaxed text-slate-700 dark:text-slate-300 whitespace-pre-line">
                {insights.summary}
              </p>

              <div className="space-y-1.5">
                <p className="text-[11px] font-bold uppercase tracking-wider text-slate-400">Key Metrics</p>
                {insights.highlights?.map((h, i) => (
                  <div key={i} className="flex items-center gap-2 text-xs font-medium text-slate-800 dark:text-slate-200 bg-slate-50 dark:bg-slate-800/60 px-3 py-2 rounded-xl">
                    <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600 shrink-0" />
                    <span>{h}</span>
                  </div>
                ))}
              </div>

              <div className="space-y-1.5">
                <p className="text-[11px] font-bold uppercase tracking-wider text-slate-400">Recommendations</p>
                {insights.recommendations?.map((r, i) => (
                  <p key={i} className="text-xs text-slate-600 dark:text-slate-400 pl-3 border-l-2 border-blue-500/40">
                    {r}
                  </p>
                ))}
              </div>
            </div>
          ) : null}
        </Card>

        {/* Conversational Assistant */}
        <Card className="lg:col-span-2 flex flex-col h-[560px]">
          <div className="p-4 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
            <div className="flex items-center gap-2.5">
              <Bot className="h-5 w-5 text-blue-600" />
              <div>
                <h3 className="text-sm font-bold">Natural Language Analytics Assistant</h3>
                <p className="text-[11px] text-slate-500">Zero fabricated figures — strictly grounded in your portal scope</p>
              </div>
            </div>
          </div>

          <div className="flex-1 overflow-y-auto p-4 space-y-4">
            {messages.length === 0 ? (
              <div className="h-full flex flex-col items-center justify-center text-center px-4">
                <div className="h-12 w-12 rounded-2xl bg-blue-50 dark:bg-blue-950/60 text-blue-600 flex items-center justify-center mb-3">
                  <Sparkles className="h-6 w-6" />
                </div>
                <h4 className="text-sm font-bold text-slate-900 dark:text-white">Ask SMART ATTEND AI</h4>
                <p className="text-xs text-slate-500 max-w-md mt-1 mb-5">
                  Ask questions in plain English. The Java backend calculates exact attendance statistics before sending them to Groq AI for explanation.
                </p>
                <div className="flex flex-wrap justify-center gap-2 max-w-xl">
                  {prompts.map((p, idx) => (
                    <button
                      key={idx}
                      onClick={() => askQuestion(p)}
                      className="text-left text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800 text-slate-700 dark:text-slate-300 transition-colors"
                    >
                      {p}
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              messages.map((m, i) => (
                <div key={i} className={`flex ${m.role === 'user' ? 'justify-end' : 'justify-start'}`}>
                  <div
                    className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm leading-relaxed whitespace-pre-line ${
                      m.role === 'user'
                        ? 'bg-slate-900 text-white dark:bg-blue-700'
                        : 'bg-slate-100 dark:bg-slate-800 text-slate-800 dark:text-slate-100'
                    }`}
                  >
                    {m.text}
                    {m.role === 'assistant' && (
                      <div className="mt-2 pt-1.5 border-t border-slate-200/60 dark:border-slate-700 text-[10px] text-slate-500 dark:text-slate-400">
                        {m.liveGroq ? `Groq (${m.model}) · Verified DB Context` : 'Verified Backend Calculation'}
                      </div>
                    )}
                  </div>
                </div>
              ))
            )}
            {asking && (
              <div className="flex justify-start">
                <div className="bg-slate-100 dark:bg-slate-800 rounded-2xl px-4 py-3 text-xs text-slate-500 animate-pulse">
                  Analyzing verified attendance records...
                </div>
              </div>
            )}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              askQuestion();
            }}
            className="p-3 border-t border-slate-100 dark:border-slate-800 flex items-center gap-2"
          >
            <input
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask about attendance percentages, low-attendance alerts, or trends..."
              className="flex-1 rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-800 px-3.5 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
            <Button type="submit" theme={roleTheme} loading={asking}>
              <Send className="h-4 w-4" /> Ask
            </Button>
          </form>
        </Card>
      </div>
    </div>
  );
}
