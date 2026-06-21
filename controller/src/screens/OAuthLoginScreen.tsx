import React, { useState, useCallback, useRef } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  ActivityIndicator,
  Alert,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { WebView } from 'react-native-webview';
import { useAppStore } from '../store/useAppStore';
import { oauthService } from '../services/OAuthService';
import { colors, spacing, fontSize, borderRadius } from '../theme';

interface Props {
  onAuthenticated: () => void;
  onClose: () => void;
}

export default function OAuthLoginScreen({ onAuthenticated, onClose }: Props) {
  const { eventsBaseUrl, setEventsAuth } = useAppStore();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const webViewRef = useRef<any>(null);

  const loginUrl = `${eventsBaseUrl}/api/auth/sign-in/social`;

  const handleNavigationStateChange = useCallback(
    async (navState: any) => {
      const url = navState.url;
      if (url.includes('/api/auth/callback') || url.includes('session_token')) {
        try {
          const cookieMatch = url.match(/session_token=([^;&\s]+)/);
          if (cookieMatch) {
            const token = cookieMatch[1];
            oauthService.setAuthToken(token);
            oauthService.setBaseUrl(eventsBaseUrl);
            const user = await oauthService.getSession();
            if (user) {
              setEventsAuth({ isAuthenticated: true, user, token });
              onAuthenticated();
            } else {
              setError('Failed to get session after login');
            }
          }
        } catch (e) {
          setError('Failed to process authentication');
        }
      }
    },
    [eventsBaseUrl, setEventsAuth, onAuthenticated],
  );

  const handleShouldStartLoadWithRequest = useCallback(
    (request: any) => {
      const url = request.url;
      if (url.includes('session_token=')) {
        const cookieMatch = url.match(/session_token=([^;&\s]+)/);
        if (cookieMatch) {
          const token = cookieMatch[1];
          oauthService.setAuthToken(token);
          oauthService.setBaseUrl(eventsBaseUrl);
          oauthService.getSession().then((user) => {
            if (user) {
              setEventsAuth({ isAuthenticated: true, user, token });
              onAuthenticated();
            }
          });
          return false;
        }
      }
      return true;
    },
    [eventsBaseUrl, setEventsAuth, onAuthenticated],
  );

  const injectedJS = `
    (function() {
      var origOpen = XMLHttpRequest.prototype.open;
      var origSetHeader = XMLHttpRequest.prototype.setRequestHeader;
      XMLHttpRequest.prototype.open = function() {
        this._url = arguments[1];
        origOpen.apply(this, arguments);
      };
      XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
        if (name === 'Cookie' && value && value.indexOf('better-auth.session_token=') !== -1) {
          window.ReactNativeWebView && window.ReactNativeWebView.postMessage(JSON.stringify({type: 'cookie', value: value}));
        }
        origSetHeader.apply(this, arguments);
      };

      var origFetch = window.fetch;
      window.fetch = function() {
        var args = arguments;
        return origFetch.apply(this, arguments).then(function(response) {
          var setCookie = response.headers.get('set-cookie');
          if (setCookie && setCookie.indexOf('better-auth.session_token=') !== -1) {
            var match = setCookie.match(/better-auth.session_token=([^;\\s]+)/);
            if (match) {
              window.ReactNativeWebView && window.ReactNativeWebView.postMessage(JSON.stringify({type: 'token', value: match[1]}));
            }
          }
          return response;
        });
      };
    })();
    true;
  `;

  const handleMessage = useCallback(
    async (event: any) => {
      try {
        const data = JSON.parse(event.nativeEvent.data);
        if (data.type === 'token' && data.value) {
          oauthService.setAuthToken(data.value);
          oauthService.setBaseUrl(eventsBaseUrl);
          const user = await oauthService.getSession();
          if (user) {
            setEventsAuth({ isAuthenticated: true, user, token: data.value });
            onAuthenticated();
          }
        }
      } catch {}
    },
    [eventsBaseUrl, setEventsAuth, onAuthenticated],
  );

  if (error) {
    return (
      <SafeAreaView style={styles.container}>
        <View style={styles.header}>
          <TouchableOpacity onPress={onClose}>
            <Text style={styles.closeButton}>Close</Text>
          </TouchableOpacity>
        </View>
        <View style={styles.center}>
          <Text style={styles.errorText}>{error}</Text>
          <TouchableOpacity
            style={styles.retryButton}
            onPress={() => setError(null)}
          >
            <Text style={styles.retryButtonText}>Retry</Text>
          </TouchableOpacity>
        </View>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.container}>
      <View style={styles.header}>
        <TouchableOpacity onPress={onClose}>
          <Text style={styles.closeButton}>Cancel</Text>
        </TouchableOpacity>
        <Text style={styles.headerTitle}>Events Platform Login</Text>
        <View style={{ width: 50 }} />
      </View>
      {loading && (
        <View style={styles.loadingOverlay}>
          <ActivityIndicator size="large" color={colors.info} />
          <Text style={styles.loadingText}>Loading login...</Text>
        </View>
      )}
      <WebView
        ref={webViewRef}
        source={{ uri: loginUrl }}
        style={styles.webview}
        onLoadEnd={() => setLoading(false)}
        onError={() => {
          setLoading(false);
          setError('Failed to load login page');
        }}
        onNavigationStateChange={handleNavigationStateChange}
        onShouldStartLoadWithRequest={handleShouldStartLoadWithRequest}
        onMessage={handleMessage}
        injectedJavaScript={injectedJS}
        sharedCookiesEnabled
        thirdPartyCookiesEnabled
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
  },
  header: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.md,
    backgroundColor: colors.surface,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  headerTitle: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  closeButton: {
    color: colors.info,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  webview: {
    flex: 1,
    backgroundColor: colors.background,
  },
  loadingOverlay: {
    ...StyleSheet.absoluteFillObject,
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: colors.background,
    zIndex: 10,
  },
  loadingText: {
    color: colors.textSecondary,
    marginTop: spacing.md,
    fontSize: fontSize.md,
  },
  center: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    padding: spacing.xl,
    gap: spacing.lg,
  },
  errorText: {
    color: colors.error,
    fontSize: fontSize.lg,
    textAlign: 'center',
  },
  retryButton: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.md,
    paddingHorizontal: spacing.xl,
    paddingVertical: spacing.md,
  },
  retryButtonText: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '700',
  },
});
