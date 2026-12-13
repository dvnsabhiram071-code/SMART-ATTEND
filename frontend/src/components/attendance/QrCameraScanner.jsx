import React, { useEffect, useRef, useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { Camera } from '@capacitor/camera';
import jsQR from 'jsqr';
import { Camera as CameraIcon, ShieldAlert, StopCircle } from 'lucide-react';

export function QrCameraScanner({ active, onDetected, onClose }) {
  const videoRef = useRef(null);
  const canvasRef = useRef(null);
  const streamRef = useRef(null);
  const rafRef = useRef(null);
  const [statusError, setStatusError] = useState('');
  const [initializing, setInitializing] = useState(true);

  useEffect(() => {
    if (!active) return undefined;
    let cancelled = false;

    const stopMedia = () => {
      if (rafRef.current) cancelAnimationFrame(rafRef.current);
      if (streamRef.current) {
        streamRef.current.getTracks().forEach((t) => t.stop());
        streamRef.current = null;
      }
    };

    const startScanner = async () => {
      setStatusError('');
      setInitializing(true);
      try {
        if (Capacitor.isNativePlatform()) {
          const perm = await Camera.requestPermissions({ permissions: ['camera'] });
          if (perm.camera !== 'granted' && perm.camera !== 'limited') {
            throw new Error('Camera permission is required to scan classroom QR codes.');
          }
        }

        if (!navigator.mediaDevices?.getUserMedia) {
          throw new Error('Camera access is not available on this device/browser.');
        }

        const stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: 'environment' } },
          audio: false,
        });
        if (cancelled) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }

        streamRef.current = stream;
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          await videoRef.current.play();
        }
        setInitializing(false);

        const tick = () => {
          if (cancelled) return;
          const video = videoRef.current;
          const canvas = canvasRef.current;
          if (video && canvas && video.readyState === video.HAVE_ENOUGH_DATA) {
            canvas.width = video.videoWidth;
            canvas.height = video.videoHeight;
            const ctx = canvas.getContext('2d', { willReadFrequently: true });
            ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
            const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
            const code = jsQR(imageData.data, imageData.width, imageData.height, {
              inversionAttempts: 'dontInvert',
            });
            if (code?.data) {
              stopMedia();
              onDetected(code.data.trim());
              return;
            }
          }
          rafRef.current = requestAnimationFrame(tick);
        };
        rafRef.current = requestAnimationFrame(tick);
      } catch (err) {
        setInitializing(false);
        setStatusError(err?.message || 'Unable to start camera scanner. Enter token manually instead.');
      }
    };

    startScanner();
    return () => {
      cancelled = true;
      stopMedia();
    };
  }, [active, onDetected]);

  if (!active) return null;

  return (
    <div className="space-y-3">
      {statusError ? (
        <div className="rounded-xl border border-amber-300 bg-amber-50 dark:bg-amber-950/50 dark:border-amber-800 p-3 text-xs text-amber-800 dark:text-amber-200 flex items-start gap-2">
          <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
          <span>{statusError}</span>
        </div>
      ) : (
        <div className="relative overflow-hidden rounded-2xl bg-slate-950 aspect-[4/3] w-full flex items-center justify-center border border-slate-200 dark:border-slate-800">
          <video ref={videoRef} playsInline muted className="h-full w-full object-cover" />
          <canvas ref={canvasRef} className="hidden" />
          <div className="pointer-events-none absolute inset-6 rounded-xl border-2 border-violet-400/80 shadow-[0_0_0_9999px_rgba(15,23,42,0.35)]" />
          {initializing && (
            <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 bg-slate-950/70 text-white text-xs">
              <CameraIcon className="h-6 w-6 animate-pulse text-violet-300" />
              <span>Starting camera...</span>
            </div>
          )}
        </div>
      )}

      <div className="flex items-center justify-between text-xs">
        <span className="text-slate-500">Point your rear camera at the faculty QR screen</span>
        <button
          type="button"
          onClick={onClose}
          className="inline-flex items-center gap-1 font-semibold text-slate-600 dark:text-slate-300 hover:text-slate-900"
        >
          <StopCircle className="h-3.5 w-3.5" /> Stop Camera
        </button>
      </div>
    </div>
  );
}
