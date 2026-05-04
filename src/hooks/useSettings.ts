import { useState, useEffect, useCallback } from 'react';
import { NativeModules } from 'react-native';

const { AppSettings } = NativeModules;

export interface AiSettings {
  apiKey: string;
  baseUrl: string;
  model: string;
  targetLang: string;
}

const DEFAULTS: AiSettings = {
  apiKey: '',
  baseUrl: 'https://openrouter.ai/api/v1',
  model: 'google/gemini-2.0-flash-001',
  targetLang: 'Thai',
};

const KEYS: (keyof AiSettings)[] = ['apiKey', 'baseUrl', 'model', 'targetLang'];

export const LANGUAGES = [
  'Thai',
  'English',
  'Japanese',
  'Korean',
  'Chinese (Simplified)',
  'Chinese (Traditional)',
  'Vietnamese',
  'Indonesian',
  'Malay',
  'French',
  'German',
  'Spanish',
  'Portuguese',
  'Russian',
  'Arabic',
  'Hindi',
];

export function useSettings() {
  const [settings, setSettings] = useState<AiSettings>(DEFAULTS);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    (async () => {
      try {
        const all = await AppSettings.getAll();
        setSettings({
          apiKey: all.apiKey ?? DEFAULTS.apiKey,
          baseUrl: all.baseUrl ?? DEFAULTS.baseUrl,
          model: all.model ?? DEFAULTS.model,
          targetLang: all.targetLang ?? DEFAULTS.targetLang,
        });
      } catch (_e) {
      } finally {
        setLoaded(true);
      }
    })();
  }, []);

  const save = useCallback(async (s: AiSettings) => {
    for (const key of KEYS) {
      await AppSettings.setString(key, s[key]);
    }
    setSettings(s);
  }, []);

  const isConfigured = settings.apiKey.length > 0;

  return { settings, loaded, save, isConfigured, defaults: DEFAULTS };
}
