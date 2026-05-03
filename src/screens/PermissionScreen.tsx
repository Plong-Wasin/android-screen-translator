import React from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  Linking,
  Alert,
} from 'react-native';
import { useScreenTranslator } from '../hooks/useScreenTranslator';

export function PermissionScreen({ onPermissionGranted }: { onPermissionGranted: () => void }) {
  const { hasOverlayPermission, checkOverlayPermission } = useScreenTranslator();

  const checkPermissions = async () => {
    await checkOverlayPermission();
    if (await checkOverlayPermission()) {
      onPermissionGranted();
    }
  };

  const openSettings = () => {
    Linking.openSettings();
  };

  React.useEffect(() => {
    checkPermissions();
  }, []);

  return (
    <View style={styles.container}>
      <Text style={styles.title}>Permissions Required</Text>

      <View style={styles.permissionItem}>
        <Text style={styles.permissionTitle}>Overlay Permission</Text>
        <Text style={styles.permissionDescription}>
          This app needs permission to draw over other apps to display translated text.
        </Text>
        <View style={styles.permissionStatus}>
          <Text style={styles.permissionStatusText}>
            Status: {hasOverlayPermission ? 'Granted ✓' : 'Not Granted ✗'}
          </Text>
        </View>
      </View>

      <View style={styles.permissionItem}>
        <Text style={styles.permissionTitle}>Screen Capture Permission</Text>
        <Text style={styles.permissionDescription}>
          This app needs permission to capture your screen for text recognition.
        </Text>
        <Text style={styles.permissionNote}>
          You'll be prompted to grant this permission when you start capture.
        </Text>
      </View>

      <View style={styles.instructions}>
        <Text style={styles.instructionsTitle}>How to Enable Overlay Permission:</Text>
        <Text style={styles.instructionsText}>
          1. Tap the "Open Settings" button below
        </Text>
        <Text style={styles.instructionsText}>
          2. Find "Screen Translator" in the apps list
        </Text>
        <Text style={styles.instructionsText}>
          3. Tap "Draw over other apps" or "Display over other apps"
        </Text>
        <Text style={styles.instructionsText}>
          4. Enable the permission
        </Text>
        <Text style={styles.instructionsText}>
          5. Return to this app
        </Text>
      </View>

      <View style={styles.buttons}>
        <TouchableOpacity style={styles.settingsButton} onPress={openSettings}>
          <Text style={styles.settingsButtonText}>Open Settings</Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={styles.continueButton}
          onPress={async () => {
            await checkPermissions();
            if (hasOverlayPermission) {
              onPermissionGranted();
            } else {
              Alert.alert(
                'Permission Required',
                'Please enable overlay permission in settings to continue.'
              );
            }
          }}
        >
          <Text style={styles.continueButtonText}>Continue</Text>
        </TouchableOpacity>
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
  title: {
    fontSize: 28,
    fontWeight: 'bold',
    color: '#333',
    marginBottom: 30,
  },
  permissionItem: {
    backgroundColor: '#fff',
    padding: 20,
    borderRadius: 8,
    marginBottom: 20,
  },
  permissionTitle: {
    fontSize: 18,
    fontWeight: 'bold',
    color: '#333',
    marginBottom: 10,
  },
  permissionDescription: {
    fontSize: 14,
    color: '#666',
    marginBottom: 10,
  },
  permissionNote: {
    fontSize: 12,
    color: '#999',
    fontStyle: 'italic',
  },
  permissionStatus: {
    marginTop: 10,
  },
  permissionStatusText: {
    fontSize: 14,
    fontWeight: 'bold',
    color: '#4CAF50',
  },
  instructions: {
    backgroundColor: '#e3f2fd',
    padding: 15,
    borderRadius: 8,
    marginBottom: 30,
  },
  instructionsTitle: {
    fontSize: 16,
    fontWeight: 'bold',
    color: '#1976D2',
    marginBottom: 10,
  },
  instructionsText: {
    fontSize: 14,
    color: '#333',
    marginBottom: 5,
  },
  buttons: {
    gap: 10,
  },
  settingsButton: {
    backgroundColor: '#FF9800',
    padding: 18,
    borderRadius: 8,
    alignItems: 'center',
  },
  settingsButtonText: {
    color: '#fff',
    fontSize: 18,
    fontWeight: 'bold',
  },
  continueButton: {
    backgroundColor: '#4CAF50',
    padding: 18,
    borderRadius: 8,
    alignItems: 'center',
  },
  continueButtonText: {
    color: '#fff',
    fontSize: 18,
    fontWeight: 'bold',
  },
});
