import React, { useState, useEffect } from 'react';
import {
  View,
  Text,
  TextInput,
  StyleSheet,
  TouchableOpacity,
  ScrollView,
  Alert,
} from 'react-native';
import { useSettings, LANGUAGES } from '../hooks/useSettings';
import type { AiSettings } from '../hooks/useSettings';

interface Props {
  onBack: () => void;
}

export function SettingsScreen({ onBack }: Props) {
  const { settings: saved, save, defaults } = useSettings();
  const [apiKey, setApiKey] = useState('');
  const [baseUrl, setBaseUrl] = useState('');
  const [model, setModel] = useState('');
  const [targetLang, setTargetLang] = useState('');
  const [langPickerOpen, setLangPickerOpen] = useState(false);

  useEffect(() => {
    setApiKey(saved.apiKey);
    setBaseUrl(saved.baseUrl);
    setModel(saved.model);
    setTargetLang(saved.targetLang);
  }, [saved]);

  const handleSave = async () => {
    const trimmed: AiSettings = {
      apiKey: apiKey.trim(),
      baseUrl: baseUrl.trim() || defaults.baseUrl,
      model: model.trim() || defaults.model,
      targetLang: targetLang || defaults.targetLang,
    };

    await save(trimmed);
    Alert.alert('Saved', 'Settings saved successfully.');
  };

  return (
    <View style={styles.container}>
      <View style={styles.header}>
        <TouchableOpacity onPress={onBack}>
          <Text style={styles.backButton}>← Back</Text>
        </TouchableOpacity>
        <Text style={styles.title}>Settings</Text>
        <View style={{ width: 60 }} />
      </View>

      <ScrollView style={styles.form}>
        <View style={styles.section}>
          <Text style={styles.sectionTitle}>AI API Configuration</Text>
          <Text style={styles.sectionDesc}>
            Connect to any OpenAI-compatible API (OpenRouter, OpenAI, etc.)
          </Text>
        </View>

        <View style={styles.field}>
          <Text style={styles.label}>API Key</Text>
          <TextInput
            style={styles.input}
            value={apiKey}
            onChangeText={setApiKey}
            placeholder="sk-..."
            placeholderTextColor="#999"
            secureTextEntry
            autoCapitalize="none"
            autoCorrect={false}
          />
        </View>

        <View style={styles.field}>
          <Text style={styles.label}>Base URL</Text>
          <TextInput
            style={styles.input}
            value={baseUrl}
            onChangeText={setBaseUrl}
            placeholder={defaults.baseUrl}
            placeholderTextColor="#999"
            autoCapitalize="none"
            autoCorrect={false}
            keyboardType="url"
          />
        </View>

        <View style={styles.field}>
          <Text style={styles.label}>Model</Text>
          <TextInput
            style={styles.input}
            value={model}
            onChangeText={setModel}
            placeholder={defaults.model}
            placeholderTextColor="#999"
            autoCapitalize="none"
            autoCorrect={false}
          />
        </View>

        {/* Target Language */}
        <View style={styles.section}>
          <Text style={styles.sectionTitle}>Translation</Text>
        </View>

        <View style={styles.field}>
          <Text style={styles.label}>Target Language</Text>
          <TouchableOpacity
            style={styles.input}
            onPress={() => setLangPickerOpen(!langPickerOpen)}
          >
            <Text style={targetLang ? styles.inputText : styles.inputPlaceholder}>
              {targetLang || defaults.targetLang}
            </Text>
          </TouchableOpacity>

          {langPickerOpen && (
            <View style={styles.langPicker}>
              <ScrollView nestedScrollEnabled style={styles.langScroll}>
                {LANGUAGES.map((lang) => (
                  <TouchableOpacity
                    key={lang}
                    style={[
                      styles.langItem,
                      targetLang === lang && styles.langItemActive,
                    ]}
                    onPress={() => {
                      setTargetLang(lang);
                      setLangPickerOpen(false);
                    }}
                  >
                    <Text
                      style={[
                        styles.langItemText,
                        targetLang === lang && styles.langItemTextActive,
                      ]}
                    >
                      {lang}
                    </Text>
                  </TouchableOpacity>
                ))}
              </ScrollView>
            </View>
          )}
        </View>

        <TouchableOpacity style={styles.saveButton} onPress={handleSave}>
          <Text style={styles.saveButtonText}>Save Settings</Text>
        </TouchableOpacity>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#f5f5f5',
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    padding: 15,
    backgroundColor: '#fff',
    borderBottomWidth: 1,
    borderBottomColor: '#ddd',
  },
  backButton: {
    fontSize: 16,
    color: '#007AFF',
    width: 60,
  },
  title: {
    fontSize: 18,
    fontWeight: 'bold',
    color: '#333',
  },
  form: {
    flex: 1,
    padding: 20,
  },
  section: {
    marginBottom: 25,
  },
  sectionTitle: {
    fontSize: 20,
    fontWeight: 'bold',
    color: '#333',
    marginBottom: 5,
  },
  sectionDesc: {
    fontSize: 14,
    color: '#666',
  },
  field: {
    marginBottom: 20,
  },
  label: {
    fontSize: 14,
    fontWeight: '600',
    color: '#333',
    marginBottom: 8,
  },
  input: {
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#ddd',
    borderRadius: 8,
    padding: 14,
    fontSize: 16,
    color: '#333',
    justifyContent: 'center',
  },
  inputText: {
    fontSize: 16,
    color: '#333',
  },
  inputPlaceholder: {
    fontSize: 16,
    color: '#999',
  },
  langPicker: {
    marginTop: 8,
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#ddd',
    borderRadius: 8,
    maxHeight: 220,
  },
  langScroll: {
    maxHeight: 220,
  },
  langItem: {
    padding: 14,
    borderBottomWidth: 1,
    borderBottomColor: '#f0f0f0',
  },
  langItemActive: {
    backgroundColor: '#E3F2FD',
  },
  langItemText: {
    fontSize: 16,
    color: '#333',
  },
  langItemTextActive: {
    color: '#007AFF',
    fontWeight: '600',
  },
  saveButton: {
    backgroundColor: '#007AFF',
    padding: 16,
    borderRadius: 8,
    alignItems: 'center',
    marginTop: 10,
    marginBottom: 40,
  },
  saveButtonText: {
    color: '#fff',
    fontSize: 18,
    fontWeight: 'bold',
  },
});
