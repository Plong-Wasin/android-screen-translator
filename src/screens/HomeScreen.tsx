import React, { useState, useEffect } from 'react';
import {
  View,
  Text,
  StyleSheet,
  ScrollView,
  TouchableOpacity,
  Alert,
  Platform,
  ActivityIndicator,
} from 'react-native';
import { useScreenTranslator } from '../hooks/useScreenTranslator';
import { useSettings } from '../hooks/useSettings';
import { analyzeScreen } from '../services/aiService';

interface Props {
  onOpenSettings: () => void;
}

export function HomeScreen({ onOpenSettings }: Props) {
  const {
    isCapturing,
    detectedText,
    mode,
    setMode,
    hasOverlayPermission,
    logs,
    clearLogs,
    copyLogs,
    startCapture,
    stopCapture,
    setAiMode,
    aiCaptureData,
  } = useScreenTranslator();

  const { settings, isConfigured } = useSettings();
  const [aiEnabled, setAiEnabled] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);

  // Sync AI mode to native when toggled
  useEffect(() => {
    setAiMode(aiEnabled);
  }, [aiEnabled]);

  // Handle AI capture data from native overlay button
  useEffect(() => {
    if (!aiCaptureData || !aiEnabled) return;

    const processAi = async () => {
      setAiLoading(true);
      try {
        const textBlocks = aiCaptureData.textBlocks || [];
        if (textBlocks.length === 0) {
          return;
        }

        const mergedGroups = await analyzeScreen(
          aiCaptureData.imageBase64,
          textBlocks,
          settings
        );

        // Send translated groups to native overlay
        const { NativeModules } = require('react-native');
        const overlayJson = JSON.stringify(
          mergedGroups.map((g: any) => ({
            text: g.translated || g.text,
            boundingBox: g.boundingBox,
          }))
        );
        await NativeModules.ScreenTranslator.updateOverlayFromAI(overlayJson);
      } catch (e: any) {
        Alert.alert('AI Error', e.message || 'Failed to analyze screen.');
      } finally {
        setAiLoading(false);
      }
    };

    processAi();
  }, [aiCaptureData]);

  const handleStartCapture = async () => {
    if (!hasOverlayPermission) {
      Alert.alert(
        'Permission Required',
        'Please enable overlay permission in Settings > Apps > Screen Translator > Draw over other apps',
        [
          { text: 'Cancel', style: 'cancel' },
          { text: 'OK', onPress: () => {} },
        ]
      );
      return;
    }

    try {
      await startCapture();
    } catch (_e: any) {
      Alert.alert('Error', 'Failed to start capture. Please try again.');
    }
  };

  const handleStopCapture = async () => {
    try {
      await stopCapture();
    } catch (_e) {
      Alert.alert('Error', 'Failed to stop capture. Please try again.');
    }
  };

  return (
    <View style={styles.container}>
      <View style={styles.topBar}>
        <Text style={styles.title}>Screen Translator</Text>
        <TouchableOpacity onPress={onOpenSettings}>
          <Text style={styles.settingsButton}>⚙ Settings</Text>
        </TouchableOpacity>
      </View>

      {/* Mode Selector */}
      <View style={styles.modeSelector}>
        <TouchableOpacity
          style={[styles.modeButton, mode === 'on-demand' && styles.modeButtonActive]}
          onPress={() => setMode('on-demand')}
          disabled={isCapturing}
        >
          <Text style={[styles.modeButtonText, mode === 'on-demand' && styles.modeButtonTextActive]}>
            On-Demand
          </Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={[styles.modeButton, mode === 'semi-realtime' && styles.modeButtonActive]}
          onPress={() => setMode('semi-realtime')}
          disabled={isCapturing}
        >
          <Text style={[styles.modeButtonText, mode === 'semi-realtime' && styles.modeButtonTextActive]}>
            Semi Real-Time
          </Text>
        </TouchableOpacity>
      </View>

      <Text style={styles.modeDescription}>
        {mode === 'on-demand'
          ? aiEnabled
            ? `Tap overlay button to capture → AI groups & translates to ${settings.targetLang || 'Thai'}`
            : 'Capture single frames when you tap the button'
          : 'Automatically capture and process every 500ms'}
      </Text>

      {/* AI Toggle (on-demand only) */}
      {mode === 'on-demand' && (
        <View style={styles.aiRow}>
          <Text style={styles.aiLabel}>AI Text Grouping</Text>
          <TouchableOpacity
            style={[styles.aiToggle, aiEnabled && styles.aiToggleActive]}
            onPress={() => {
              if (!aiEnabled && !isConfigured) {
                Alert.alert('AI Not Configured', 'Set up your API key in Settings first.');
                return;
              }
              setAiEnabled(!aiEnabled);
            }}
          >
            <Text style={[styles.aiToggleText, aiEnabled && styles.aiToggleTextActive]}>
              {aiEnabled ? 'ON' : 'OFF'}
            </Text>
          </TouchableOpacity>
        </View>
      )}

      {/* AI Loading Indicator */}
      {aiLoading && (
        <View style={styles.aiLoadingBar}>
          <ActivityIndicator size="small" color="#9C27B0" />
          <Text style={styles.aiLoadingText}>Processing with AI...</Text>
        </View>
      )}

      {/* Controls */}
      {!isCapturing ? (
        <TouchableOpacity style={styles.startButton} onPress={handleStartCapture}>
          <Text style={styles.startButtonText}>Start Capture</Text>
        </TouchableOpacity>
      ) : (
        <View style={styles.activeControls}>
          <TouchableOpacity style={styles.stopButton} onPress={handleStopCapture}>
            <Text style={styles.stopButtonText}>Stop Capture</Text>
          </TouchableOpacity>
        </View>
      )}

      {/* Status */}
      <View style={styles.statusContainer}>
        <Text style={styles.statusText}>Status: {isCapturing ? 'Active' : 'Inactive'}</Text>
        <Text style={styles.statusText}>
          Permission: {hasOverlayPermission ? 'Granted' : 'Denied'}
        </Text>
        <Text style={styles.statusText}>
          Mode: {mode === 'on-demand' ? 'On-Demand' : 'Semi Real-Time'}
          {aiEnabled && mode === 'on-demand' ? ' + AI' : ''}
        </Text>
        <Text style={styles.statusText}>
          AI: {isConfigured ? 'Configured' : 'Not configured'}
        </Text>
      </View>

      {/* Detected Text (Debug) */}
      {detectedText.length > 0 && (
        <View style={styles.detectedTextContainer}>
          <Text style={styles.detectedTextTitle}>Detected Text:</Text>
          <ScrollView style={styles.detectedTextScroll}>
            {detectedText.map((block, index) => (
              <View key={index} style={styles.textBlock}>
                <Text style={styles.textBlockText}>{block.text}</Text>
                <Text style={styles.textBlockBox}>
                  Box: {`${block.boundingBox.left}, ${block.boundingBox.top}, ${block.boundingBox.right}, ${block.boundingBox.bottom}`}
                </Text>
              </View>
            ))}
          </ScrollView>
        </View>
      )}

      {/* Debug Logs */}
      <View style={styles.logsContainer}>
        <View style={styles.logsHeader}>
          <Text style={styles.logsTitle}>Debug Logs ({logs.length})</Text>
          <View style={styles.logButtons}>
            {logs.length > 0 && (
              <>
                <TouchableOpacity style={styles.logButton} onPress={async () => {
                  const success = await copyLogs();
                  Alert.alert(success ? 'Success' : 'Error', success ? 'Logs copied to clipboard' : 'Failed to copy logs');
                }}>
                  <Text style={styles.logButtonText}>Copy</Text>
                </TouchableOpacity>
                <TouchableOpacity style={[styles.logButton, styles.clearButton]} onPress={clearLogs}>
                  <Text style={styles.logButtonText}>Clear</Text>
                </TouchableOpacity>
              </>
            )}
          </View>
        </View>
        <ScrollView style={styles.logsScroll}>
          {logs.length === 0 ? (
            <Text style={styles.noLogs}>No logs yet. Press "Start Capture" to begin.</Text>
          ) : (
            logs.map((log, index) => (
              <Text key={index} style={[
                styles.logText,
                log.includes('ERROR') && styles.logError,
                log.includes('OCR detected') && styles.logSuccess,
                log.includes('AI') && styles.logAi,
              ]}>
                {log}
              </Text>
            ))
          )}
        </ScrollView>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#f5f5f5',
    padding: 20,
  },
  topBar: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 20,
  },
  title: {
    fontSize: 28,
    fontWeight: 'bold',
    color: '#333',
  },
  settingsButton: {
    fontSize: 16,
    color: '#007AFF',
  },
  modeSelector: {
    flexDirection: 'row',
    marginBottom: 10,
  },
  modeButton: {
    flex: 1,
    padding: 15,
    marginHorizontal: 5,
    borderRadius: 8,
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#ddd',
  },
  modeButtonActive: {
    backgroundColor: '#007AFF',
    borderColor: '#007AFF',
  },
  modeButtonText: {
    textAlign: 'center',
    fontSize: 14,
    color: '#333',
  },
  modeButtonTextActive: {
    color: '#fff',
    fontWeight: 'bold',
  },
  modeDescription: {
    fontSize: 14,
    color: '#666',
    marginBottom: 15,
    textAlign: 'center',
  },
  aiRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: '#fff',
    padding: 15,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#ddd',
    marginBottom: 15,
  },
  aiLabel: {
    fontSize: 16,
    color: '#333',
    fontWeight: '600',
  },
  aiToggle: {
    paddingHorizontal: 20,
    paddingVertical: 8,
    borderRadius: 20,
    backgroundColor: '#ddd',
  },
  aiToggleActive: {
    backgroundColor: '#9C27B0',
  },
  aiToggleText: {
    fontSize: 14,
    fontWeight: 'bold',
    color: '#666',
  },
  aiToggleTextActive: {
    color: '#fff',
  },
  aiLoadingBar: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    padding: 10,
    backgroundColor: '#F3E5F5',
    borderRadius: 8,
    marginBottom: 15,
    gap: 8,
  },
  aiLoadingText: {
    fontSize: 14,
    color: '#9C27B0',
    fontWeight: '600',
  },
  startButton: {
    backgroundColor: '#4CAF50',
    padding: 18,
    borderRadius: 8,
    alignItems: 'center',
  },
  startButtonText: {
    color: '#fff',
    fontSize: 18,
    fontWeight: 'bold',
  },
  activeControls: {
    gap: 10,
  },
  stopButton: {
    backgroundColor: '#f44336',
    padding: 18,
    borderRadius: 8,
    alignItems: 'center',
  },
  stopButtonText: {
    color: '#fff',
    fontSize: 18,
    fontWeight: 'bold',
  },
  statusContainer: {
    marginTop: 20,
    padding: 15,
    backgroundColor: '#fff',
    borderRadius: 8,
  },
  statusText: {
    fontSize: 14,
    color: '#333',
    marginBottom: 5,
  },
  detectedTextContainer: {
    marginTop: 15,
    flex: 1,
  },
  detectedTextTitle: {
    fontSize: 16,
    fontWeight: 'bold',
    color: '#333',
    marginBottom: 10,
  },
  detectedTextScroll: {
    flex: 1,
    backgroundColor: '#fff',
    borderRadius: 8,
    padding: 10,
  },
  textBlock: {
    marginBottom: 15,
    paddingBottom: 15,
    borderBottomWidth: 1,
    borderBottomColor: '#eee',
  },
  textBlockText: {
    fontSize: 14,
    color: '#333',
    marginBottom: 5,
  },
  textBlockBox: {
    fontSize: 12,
    color: '#999',
  },
  logsContainer: {
    marginTop: 15,
    height: 180,
    backgroundColor: '#fff',
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#ddd',
  },
  logsHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    padding: 10,
    borderBottomWidth: 1,
    borderBottomColor: '#ddd',
  },
  logsTitle: {
    fontSize: 14,
    fontWeight: 'bold',
    color: '#333',
  },
  logButtons: {
    flexDirection: 'row',
    gap: 5,
  },
  logButton: {
    paddingHorizontal: 12,
    paddingVertical: 6,
    backgroundColor: '#007AFF',
    borderRadius: 4,
  },
  clearButton: {
    backgroundColor: '#f44336',
  },
  logButtonText: {
    color: '#fff',
    fontSize: 12,
    fontWeight: 'bold',
  },
  logsScroll: {
    flex: 1,
    padding: 10,
  },
  noLogs: {
    fontSize: 12,
    color: '#999',
    textAlign: 'center',
    marginTop: 20,
  },
  logText: {
    fontSize: 11,
    color: '#333',
    marginBottom: 4,
    fontFamily: Platform.OS === 'ios' ? 'Courier' : 'monospace',
  },
  logError: {
    color: '#f44336',
    fontWeight: 'bold',
  },
  logSuccess: {
    color: '#4CAF50',
  },
  logAi: {
    color: '#9C27B0',
  },
});
