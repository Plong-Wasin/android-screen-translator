/**
 * Screen Translator - Phase 1: OCR + Overlay
 * https://github.com/facebook/react-native
 *
 * @format
 */

import React, { useState } from 'react';
import { StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { HomeScreen } from './src/screens/HomeScreen';
import { PermissionScreen } from './src/screens/PermissionScreen';

function App() {
  const [permissionsGranted, setPermissionsGranted] = useState(false);

  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" backgroundColor="#f5f5f5" />
      <View style={styles.container}>
        {!permissionsGranted ? (
          <PermissionScreen onPermissionGranted={() => setPermissionsGranted(true)} />
        ) : (
          <HomeScreen />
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
