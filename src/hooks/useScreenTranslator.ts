import { useState, useEffect, useRef } from 'react';
import { NativeModules, NativeEventEmitter, Platform, Clipboard, AppState } from 'react-native';

const { ScreenTranslator } = NativeModules;

interface TextBlock {
  text: string;
  boundingBox: {
    left: number;
    top: number;
    right: number;
    bottom: number;
  };
}

export function useScreenTranslator() {
  const [isCapturing, setIsCapturing] = useState(false);
  const [detectedText, setDetectedText] = useState<TextBlock[]>([]);
  const [mode, setMode] = useState<'on-demand' | 'semi-realtime'>('on-demand');
  const [hasOverlayPermission, setHasOverlayPermission] = useState(false);
  const [logs, setLogs] = useState<string[]>([]);
  const [aiCaptureData, setAiCaptureData] = useState<any>(null);
  const pendingStartRef = useRef(false);
  const modeRef = useRef(mode);
  const isCapturingRef = useRef(isCapturing);

  useEffect(() => { modeRef.current = mode; }, [mode]);
  useEffect(() => { isCapturingRef.current = isCapturing; }, [isCapturing]);

  // Main event listeners — runs once
  useEffect(() => {
    checkOverlayPermission();

    if (Platform.OS !== 'android' || !ScreenTranslator) return;

    const emitter = new NativeEventEmitter(ScreenTranslator);

    const textSub = emitter.addListener('onTextDetected', (data: string) => {
      try { setDetectedText(JSON.parse(data)); } catch (_e) {}
    });

    const logSub = emitter.addListener('onLog', (msg: string) => {
      const ts = new Date().toLocaleTimeString();
      setLogs(prev => [`[${ts}] ${msg}`, ...prev]);
    });

    const permSub = emitter.addListener('onPermissionGranted', (granted: boolean) => {
      if (granted && pendingStartRef.current) {
        pendingStartRef.current = false;
        startCapture();
      }
    });

    const stopSub = emitter.addListener('onCaptureStopped', () => {
      setIsCapturing(false);
      setDetectedText([]);
    });

    const modeSub = emitter.addListener('onModeChanged', (newMode: string) => {
      setMode(newMode as 'on-demand' | 'semi-realtime');
    });

    const aiSub = emitter.addListener('onAiCaptureReady', (data: any) => {
      setAiCaptureData(data);
    });

    return () => {
      textSub.remove();
      logSub.remove();
      permSub.remove();
      stopSub.remove();
      modeSub.remove();
      aiSub.remove();
    };
  }, []);

  // Separate AppState listener — uses ref to avoid stale closure
  useEffect(() => {
    if (Platform.OS !== 'android' || !ScreenTranslator) return;

    const sub = AppState.addEventListener('change', (nextState) => {
      if (nextState === 'active' && isCapturingRef.current) {
        ScreenTranslator.isCaptureActive().then((active: boolean) => {
          if (!active) {
            setIsCapturing(false);
            setDetectedText([]);
          }
        }).catch(() => {});
      }
    });

    return () => sub.remove();
  }, []);

  const checkOverlayPermission = async () => {
    try {
      if (ScreenTranslator) {
        const has = await ScreenTranslator.checkOverlayPermission();
        setHasOverlayPermission(has);
        return has;
      }
    } catch (_e) {}
    return false;
  };

  const startCapture = async () => {
    try {
      if (ScreenTranslator) {
        const result = await ScreenTranslator.startCapture(modeRef.current);
        if (result === 'Permission requested. Please grant permission and try again.') {
          pendingStartRef.current = true;
          return;
        }
        setIsCapturing(true);
      }
    } catch (e) {
      console.error('Failed to start capture:', e);
      throw e;
    }
  };

  const stopCapture = async () => {
    try {
      if (ScreenTranslator) {
        await ScreenTranslator.stopCapture();
        setIsCapturing(false);
        setDetectedText([]);
      }
    } catch (e) {
      console.error('Failed to stop capture:', e);
      throw e;
    }
  };

  const setAiMode = async (enabled: boolean) => {
    try {
      if (ScreenTranslator) {
        await ScreenTranslator.setAiMode(enabled);
      }
    } catch (_e) {}
  };

  const clearLogs = () => setLogs([]);

  const copyLogs = async () => {
    try { await Clipboard.setString(logs.join('\n')); return true; } catch (_e) { return false; }
  };

  return {
    isCapturing, detectedText, mode, setMode,
    hasOverlayPermission, logs, clearLogs, copyLogs,
    checkOverlayPermission, startCapture, stopCapture,
    setAiMode, aiCaptureData,
  };
}
