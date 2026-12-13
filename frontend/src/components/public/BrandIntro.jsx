import React, { useEffect, useRef, useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { ArrowRight } from 'lucide-react';
import { UploadedLogoIcon } from '../ui/Logo';

const BRAND_WORDS = [
  { text: 'Smart', weightClass: 'font-extrabold text-[#1668E8]' },
  { text: 'attend', weightClass: 'font-light text-[#64748B]' },
];

const EASE_OUT_EXPO = [0.22, 1, 0.36, 1];

export function BrandIntro({ onStartExit, onComplete, onSkip }) {
  const shouldReduceMotion = useReducedMotion();
  const [phase, setPhase] = useState(shouldReduceMotion ? 'tagline' : 'logo');
  const timersRef = useRef([]);

  const clearAllTimers = () => {
    timersRef.current.forEach((id) => clearTimeout(id));
    timersRef.current = [];
  };

  useEffect(() => {
    clearAllTimers();

    if (shouldReduceMotion) {
      setPhase('tagline');
      const tExit = setTimeout(() => {
        setPhase('exit');
        onStartExit?.();
      }, 900);
      const tDone = setTimeout(() => onComplete(), 1280);
      timersRef.current = [tExit, tDone];
      return clearAllTimers;
    }

    setPhase('logo');
    const tBrand = setTimeout(() => setPhase('brand'), 850);
    const tTagline = setTimeout(() => setPhase('tagline'), 2100);
    const tExit = setTimeout(() => {
      setPhase('exit');
      onStartExit?.();
    }, 3150);
    const tDone = setTimeout(() => onComplete(), 3800);

    timersRef.current = [tBrand, tTagline, tExit, tDone];
    return clearAllTimers;
  }, [shouldReduceMotion, onStartExit, onComplete]);

  const handleSkip = () => {
    clearAllTimers();
    onSkip();
  };

  const showBrand = phase === 'brand' || phase === 'tagline' || phase === 'exit';
  const showTagline = phase === 'tagline' || phase === 'exit';
  const isExiting = phase === 'exit';

  let charIndex = 0;

  return (
    <motion.div
      role="dialog"
      aria-modal="true"
      aria-label="Smart attend brand introduction"
      initial={{ opacity: 1, y: 0 }}
      animate={
        isExiting
          ? { opacity: 0, y: shouldReduceMotion ? 0 : -20 }
          : { opacity: 1, y: 0 }
      }
      transition={{ duration: shouldReduceMotion ? 0.35 : 0.62, ease: EASE_OUT_EXPO }}
      className={`fixed inset-0 z-[100] flex items-center justify-center bg-white overflow-hidden px-4 sm:px-6 ${
        isExiting ? 'pointer-events-none' : ''
      }`}
    >
      {/* Subtle ambient background glow */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_50%_45%,rgba(22,104,232,0.06),transparent_62%)]"
      />

      {/* Visible Skip Intro button in top-right corner throughout intro */}
      <button
        type="button"
        onClick={handleSkip}
        className="fixed top-[calc(1.1rem+env(safe-area-inset-top))] right-4 sm:top-7 sm:right-8 z-[110] inline-flex items-center gap-1.5 rounded-full border border-slate-200 bg-white/95 px-4 py-2 text-xs sm:text-sm font-semibold text-slate-700 shadow-sm hover:bg-slate-100 hover:text-slate-900 hover:border-slate-300 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:ring-offset-2 transition-colors"
      >
        Skip Intro
        <ArrowRight className="h-3.5 w-3.5" />
      </button>

      {/* Center stage: (1) centered logo fade-in + zoom -> (2) glides left & reveals Smart attend letter-by-letter -> (3) tagline */}
      <div className="relative flex flex-row items-center justify-center max-w-full">
        <motion.div
          layout
          initial={shouldReduceMotion ? { opacity: 0 } : { opacity: 0, scale: 0.86 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{
            layout: { duration: shouldReduceMotion ? 0 : 0.48, ease: EASE_OUT_EXPO },
            opacity: { duration: shouldReduceMotion ? 0.3 : 0.6, ease: EASE_OUT_EXPO },
            scale: { duration: shouldReduceMotion ? 0 : 0.65, ease: EASE_OUT_EXPO },
          }}
          className="shrink-0"
        >
          <UploadedLogoIcon
            mode="full"
            className="h-20 w-20 sm:h-28 sm:w-28 md:h-32 md:w-32"
          />
        </motion.div>

        {showBrand && (
          <motion.div
            initial={shouldReduceMotion ? { opacity: 0 } : { opacity: 0, x: 14 }}
            animate={{ opacity: 1, x: 0 }}
            transition={{
              x: { duration: shouldReduceMotion ? 0 : 0.45, ease: EASE_OUT_EXPO },
              opacity: { duration: 0.35, ease: EASE_OUT_EXPO },
            }}
            className="pl-2.5 sm:pl-4 md:pl-5 flex flex-col justify-center"
          >
            {/* Step 2: Letter-by-letter Smart attend matching uploaded logo typography */}
            <h1
              aria-label="Smart attend"
              className="font-display text-[1.75rem] sm:text-4xl md:text-5xl lg:text-[3.5rem] tracking-tight leading-none whitespace-nowrap flex items-baseline"
            >
              {BRAND_WORDS.map((word, wordIdx) => (
                <span key={word.text} className={`inline-flex ${wordIdx > 0 ? 'ml-2 sm:ml-2.5' : ''}`}>
                  {word.text.split('').map((letter) => {
                    const currentIdx = charIndex++;
                    return (
                      <motion.span
                        key={`${word.text}-${currentIdx}`}
                        initial={shouldReduceMotion ? { opacity: 1 } : { opacity: 0, y: 12, scale: 0.94 }}
                        animate={{ opacity: 1, y: 0, scale: 1 }}
                        transition={{
                          duration: shouldReduceMotion ? 0 : 0.36,
                          delay: shouldReduceMotion ? 0 : 0.18 + currentIdx * 0.055,
                          ease: EASE_OUT_EXPO,
                        }}
                        className={`inline-block ${word.weightClass}`}
                      >
                        {letter}
                      </motion.span>
                    );
                  })}
                </span>
              ))}
            </h1>

            {/* Step 3: Tagline below brand name */}
            <div className="mt-2 sm:mt-2.5 h-6 sm:h-8 flex flex-col justify-start">
              {showTagline && (
                <motion.p
                  initial={shouldReduceMotion ? { opacity: 0 } : { opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{
                    duration: shouldReduceMotion ? 0.25 : 0.5,
                    delay: shouldReduceMotion ? 0 : 0.08,
                    ease: EASE_OUT_EXPO,
                  }}
                  className="font-display text-xs sm:text-base md:text-lg font-light tracking-wide text-[#64748B] whitespace-nowrap"
                >
                  Learn. Attend. Succeed.
                </motion.p>
              )}
            </div>
          </motion.div>
        )}
      </div>
    </motion.div>
  );
}
