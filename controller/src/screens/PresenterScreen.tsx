import React, { useState, useEffect, useCallback } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  FlatList,
  ActivityIndicator,
  Alert,
  Modal,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useAppStore } from '../store/useAppStore';
import { oauthService } from '../services/OAuthService';
import { EventsAPIService, EventUserList, EventEntry } from '../services/EventsAPIService';
import { colors, spacing, fontSize, borderRadius } from '../theme';
import QrScanScreen from './QrScanScreen';

type RootStackParamList = {
  Connection: undefined;
  Control: undefined;
  Settings: undefined;
  Presenter: undefined;
};

type Nav = NativeStackNavigationProp<RootStackParamList, 'Presenter'>;

export default function PresenterScreen() {
  const navigation = useNavigation<Nav>();
  const {
    eventsAuth,
    events,
    selectedEventId,
    eventsBaseUrl,
    setEvents,
    setSelectedEvent,
    setEventsAuth,
    addLogEntry,
  } = useAppStore();

  const [loading, setLoading] = useState(false);
  const [showQrScanner, setShowQrScanner] = useState(false);
  const [eventsApi] = useState(() => new EventsAPIService(oauthService, eventsBaseUrl));

  const fetchEvents = useCallback(async () => {
    if (!eventsAuth.isAuthenticated) return;
    setLoading(true);
    try {
      const data = await eventsApi.getMyEvents();
      setEvents(data);
    } catch (e) {
      Alert.alert('Error', 'Failed to fetch events');
    } finally {
      setLoading(false);
    }
  }, [eventsAuth.isAuthenticated, eventsApi, setEvents]);

  useEffect(() => {
    fetchEvents();
  }, [fetchEvents]);

  const selectedEvent = events.find((e) => e.id === selectedEventId);

  const handleLogout = useCallback(async () => {
    await oauthService.logout();
    setEventsAuth({ isAuthenticated: false, user: null, token: null });
    setEvents([]);
    setSelectedEvent(null);
  }, [setEventsAuth, setEvents, setSelectedEvent]);

  const handleQrScan = useCallback(
    (data: string) => {
      setShowQrScanner(false);
      try {
        const qrData = JSON.parse(data);
        addLogEntry({ message: `QR scanned: ${qrData.name || 'device'}`, type: 'info' });
        navigation.navigate('Connection');
      } catch {
        Alert.alert('Error', 'Invalid QR code');
      }
    },
    [navigation, addLogEntry],
  );

  const renderParticipant = (entry: EventEntry, index: number) => {
    if ('type' in entry && entry.type === 'section') {
      return (
        <View key={index} style={styles.sectionHeader}>
          <Text style={styles.sectionTitle}>{entry.title}</Text>
        </View>
      );
    }
    const item = entry as { name: string; desName: string };
    return (
      <View key={index} style={styles.participantItem}>
        <View style={styles.participantInfo}>
          <Text style={styles.participantName}>{item.name}</Text>
          {item.desName ? (
            <Text style={styles.participantDesName}>{item.desName}</Text>
          ) : null}
        </View>
        <TouchableOpacity
          style={styles.recordBtn}
          onPress={() => {
            addLogEntry({
              message: `Record requested for: ${item.name}`,
              type: 'info',
            });
            navigation.navigate('Connection');
          }}
        >
          <Text style={styles.recordBtnText}>&#9679; Rec</Text>
        </TouchableOpacity>
      </View>
    );
  };

  if (!eventsAuth.isAuthenticated) {
    return (
      <SafeAreaView style={styles.container} edges={['top']}>
        <View style={styles.centerContent}>
          <Text style={styles.title}>Presenter Mode</Text>
          <Text style={styles.subtitle}>
            Login to the events platform to access presenter features
          </Text>
          <TouchableOpacity
            style={styles.loginButton}
            onPress={() => navigation.navigate('Connection')}
          >
            <Text style={styles.loginButtonText}>Go to Login</Text>
          </TouchableOpacity>
        </View>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      <View style={styles.header}>
        <View style={styles.userInfo}>
          <Text style={styles.userName}>{eventsAuth.user?.name}</Text>
          <Text style={styles.userEmail}>{eventsAuth.user?.email}</Text>
        </View>
        <TouchableOpacity style={styles.logoutBtn} onPress={handleLogout}>
          <Text style={styles.logoutBtnText}>Logout</Text>
        </TouchableOpacity>
      </View>

      <TouchableOpacity
        style={styles.qrButton}
        onPress={() => setShowQrScanner(true)}
      >
        <Text style={styles.qrIcon}>&#9641;</Text>
        <Text style={styles.qrButtonText}>Connect to Recorder</Text>
      </TouchableOpacity>

      <Modal
        visible={showQrScanner}
        animationType="slide"
        presentationStyle="fullScreen"
        onRequestClose={() => setShowQrScanner(false)}
      >
        <QrScanScreen onClose={() => setShowQrScanner(false)} />
      </Modal>

      {selectedEvent ? (
        <View style={styles.eventDetail}>
          <View style={styles.eventDetailHeader}>
            <TouchableOpacity onPress={() => setSelectedEvent(null)}>
              <Text style={styles.backButton}>&#8592; Back</Text>
            </TouchableOpacity>
            <Text style={styles.eventDetailTitle}>{selectedEvent.title}</Text>
          </View>
          <FlatList
            data={selectedEvent.data}
            keyExtractor={(_, i) => String(i)}
            renderItem={({ item, index }) => renderParticipant(item, index)}
            contentContainerStyle={styles.participantList}
          />
        </View>
      ) : (
        <View style={styles.eventsSection}>
          <View style={styles.eventsSectionHeader}>
            <Text style={styles.sectionLabel}>My Events</Text>
            <TouchableOpacity onPress={fetchEvents} disabled={loading}>
              <Text style={styles.refreshButton}>{loading ? 'Loading...' : 'Refresh'}</Text>
            </TouchableOpacity>
          </View>
          {loading && events.length === 0 ? (
            <ActivityIndicator color={colors.info} style={{ marginTop: spacing.xl }} />
          ) : (
            <FlatList
              data={events}
              keyExtractor={(item) => item.id}
              renderItem={({ item }) => (
                <TouchableOpacity
                  style={styles.eventCard}
                  onPress={() => setSelectedEvent(item.id)}
                >
                  <Text style={styles.eventTitle}>{item.title}</Text>
                  <View style={styles.eventMeta}>
                    <Text style={styles.eventMetaText}>
                      {item.data?.length || 0} participants
                    </Text>
                    <Text style={styles.eventMetaText}>
                      Expires: {new Date(item.expiredAt).toLocaleDateString()}
                    </Text>
                  </View>
                  <View style={styles.eventTags}>
                    {item.lock && (
                      <View style={styles.tag}>
                        <Text style={styles.tagText}>Locked</Text>
                      </View>
                    )}
                    {item.isPublic && (
                      <View style={[styles.tag, styles.tagPublic]}>
                        <Text style={styles.tagText}>Public</Text>
                      </View>
                    )}
                  </View>
                </TouchableOpacity>
              )}
              ListEmptyComponent={
                <Text style={styles.emptyText}>No events found</Text>
              }
              contentContainerStyle={styles.eventsList}
            />
          )}
        </View>
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
    padding: spacing.lg,
    gap: spacing.md,
  },
  centerContent: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    gap: spacing.lg,
  },
  title: {
    fontSize: fontSize.title,
    fontWeight: '800',
    color: colors.text,
    textAlign: 'center',
  },
  subtitle: {
    fontSize: fontSize.md,
    color: colors.textSecondary,
    textAlign: 'center',
    paddingHorizontal: spacing.xl,
  },
  loginButton: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.md,
    paddingHorizontal: spacing.xl,
    paddingVertical: spacing.md,
  },
  loginButtonText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  header: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: colors.surface,
    borderRadius: borderRadius.lg,
    padding: spacing.md,
  },
  userInfo: {
    flex: 1,
  },
  userName: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  userEmail: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  logoutBtn: {
    backgroundColor: colors.error,
    borderRadius: borderRadius.md,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
  },
  logoutBtnText: {
    color: colors.text,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  qrButton: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.lg,
    padding: spacing.md,
    alignItems: 'center',
    flexDirection: 'row',
    justifyContent: 'center',
    gap: spacing.sm,
  },
  qrIcon: {
    fontSize: 24,
    color: colors.text,
  },
  qrButtonText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  eventsSection: {
    flex: 1,
  },
  eventsSectionHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: spacing.md,
  },
  sectionLabel: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  refreshButton: {
    color: colors.info,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  eventsList: {
    gap: spacing.md,
  },
  eventCard: {
    backgroundColor: colors.surface,
    borderRadius: borderRadius.lg,
    padding: spacing.lg,
    borderWidth: 1,
    borderColor: colors.border,
  },
  eventTitle: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
    marginBottom: spacing.sm,
  },
  eventMeta: {
    flexDirection: 'row',
    gap: spacing.lg,
    marginBottom: spacing.sm,
  },
  eventMetaText: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  eventTags: {
    flexDirection: 'row',
    gap: spacing.sm,
  },
  tag: {
    backgroundColor: colors.warning,
    borderRadius: borderRadius.sm,
    paddingHorizontal: spacing.sm,
    paddingVertical: 2,
  },
  tagPublic: {
    backgroundColor: colors.success,
  },
  tagText: {
    color: colors.text,
    fontSize: fontSize.xs,
    fontWeight: '600',
  },
  emptyText: {
    color: colors.textMuted,
    fontSize: fontSize.md,
    textAlign: 'center',
    padding: spacing.xl,
  },
  eventDetail: {
    flex: 1,
  },
  eventDetailHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
    marginBottom: spacing.md,
  },
  backButton: {
    color: colors.info,
    fontSize: fontSize.lg,
    fontWeight: '600',
  },
  eventDetailTitle: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
    flex: 1,
  },
  participantList: {
    gap: spacing.sm,
  },
  sectionHeader: {
    backgroundColor: colors.surfaceLight,
    borderRadius: borderRadius.md,
    padding: spacing.md,
    marginTop: spacing.sm,
  },
  sectionTitle: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '700',
  },
  participantItem: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: colors.surface,
    borderRadius: borderRadius.md,
    padding: spacing.md,
    borderWidth: 1,
    borderColor: colors.border,
  },
  participantInfo: {
    flex: 1,
  },
  participantName: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  participantDesName: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  recordBtn: {
    backgroundColor: colors.primary,
    borderRadius: borderRadius.full,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
  },
  recordBtnText: {
    color: colors.text,
    fontSize: fontSize.sm,
    fontWeight: '700',
  },
});
