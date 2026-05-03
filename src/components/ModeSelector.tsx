import React from 'react';
import { View, TouchableOpacity, Text, StyleSheet } from 'react-native';

interface ModeSelectorProps {
  mode: 'on-demand' | 'semi-realtime';
  onModeChange: (mode: 'on-demand' | 'semi-realtime') => void;
  disabled?: boolean;
}

export function ModeSelector({ mode, onModeChange, disabled }: ModeSelectorProps) {
  return (
    <View style={styles.container}>
      <TouchableOpacity
        style={[styles.modeButton, mode === 'on-demand' && styles.modeButtonActive]}
        onPress={() => onModeChange('on-demand')}
        disabled={disabled}
      >
        <Text
          style={[
            styles.modeButtonText,
            mode === 'on-demand' && styles.modeButtonTextActive,
          ]}
        >
          On-Demand
        </Text>
      </TouchableOpacity>

      <TouchableOpacity
        style={[styles.modeButton, mode === 'semi-realtime' && styles.modeButtonActive]}
        onPress={() => onModeChange('semi-realtime')}
        disabled={disabled}
      >
        <Text
          style={[
            styles.modeButtonText,
            mode === 'semi-realtime' && styles.modeButtonTextActive,
          ]}
        >
          Semi Real-Time
        </Text>
      </TouchableOpacity>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flexDirection: 'row',
    backgroundColor: '#f5f5f5',
    borderRadius: 8,
    padding: 4,
  },
  modeButton: {
    flex: 1,
    padding: 12,
    borderRadius: 6,
    alignItems: 'center',
  },
  modeButtonActive: {
    backgroundColor: '#fff',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 1 },
    shadowOpacity: 0.1,
    shadowRadius: 2,
    elevation: 2,
  },
  modeButtonText: {
    fontSize: 14,
    color: '#666',
  },
  modeButtonTextActive: {
    color: '#007AFF',
    fontWeight: 'bold',
  },
});
