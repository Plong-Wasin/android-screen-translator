/**
 * Screen Translator - OCR + Overlay + AI Integration
 * @format
 */

import React, { useState } from 'react';
import { StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { HomeScreen } from './src/screens/HomeScreen';
import { SettingsScreen } from './src/screens/SettingsScreen';
import { PermissionScreen } from './src/screens/PermissionScreen';

function App() {
  const [permissionsGranted, setPermissionsGranted] = useState(false);
  const [showSettings, setShowSettings] = useState(false);

  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" backgroundColor="#f5f5f5" />
      <View style={styles.container}>
        {!permissionsGranted ? (
          <PermissionScreen onPermissionGranted={() => setPermissionsGranted(true)} />
        ) : showSettings ? (
          <SettingsScreen onBack={() => setShowSettings(false)} />
        ) : (
          <HomeScreen onOpenSettings={() => setShowSettings(true)} />
        )}
      </View>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
  },
});

export default App;
