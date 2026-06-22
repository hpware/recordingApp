import React from 'react';
import { StatusBar } from 'react-native';
import { NavigationContainer, DefaultTheme } from '@react-navigation/native';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import ConnectionScreen from './screens/ConnectionScreen';
import ControlScreen from './screens/ControlScreen';
import SettingsScreen from './screens/SettingsScreen';
import PresenterScreen from './screens/PresenterScreen';
import { colors, fontSize } from './theme';
import { useAppStore } from './store/useAppStore';

const Tab = createBottomTabNavigator();

const navTheme = {
  ...DefaultTheme,
  dark: true,
  colors: {
    ...DefaultTheme.colors,
    background: colors.background,
    card: colors.surface,
    text: colors.text,
    border: colors.border,
    primary: colors.info,
    notification: colors.primary,
  },
};

export default function App() {
  return (
    <SafeAreaProvider>
      <StatusBar barStyle="light-content" backgroundColor={colors.background} />
      <NavigationContainer theme={navTheme}>
        <Tab.Navigator
          screenOptions={{
            headerShown: false,
            tabBarActiveTintColor: colors.info,
            tabBarInactiveTintColor: colors.textMuted,
            tabBarStyle: {
              backgroundColor: colors.surface,
              borderTopColor: colors.border,
              height: 56,
              paddingBottom: 6,
            },
            tabBarLabelStyle: {
              fontSize: fontSize.xs,
              fontWeight: '600',
            },
          }}
        >
          <Tab.Screen
            name="Connection"
            component={ConnectionScreen}
            options={{
              tabBarLabel: 'Connect',
              tabBarIcon: ({ color }) => (
                <TabIcon label="&#9889;" color={color} />
              ),
            }}
          />
          <Tab.Screen
            name="Control"
            component={ControlScreen}
            options={{
              tabBarLabel: 'Control',
              tabBarIcon: ({ color }) => (
                <TabIcon label="&#9654;" color={color} />
              ),
            }}
          />
          <Tab.Screen
            name="Settings"
            component={SettingsScreen}
            options={{
              tabBarLabel: 'Settings',
              tabBarIcon: ({ color }) => (
                <TabIcon label="&#9881;" color={color} />
              ),
            }}
          />
          <Tab.Screen
            name="Presenter"
            component={PresenterScreen}
            options={{
              tabBarLabel: 'Presenter',
              tabBarIcon: ({ color }) => (
                <TabIcon label="&#127911;" color={color} />
              ),
            }}
          />
        </Tab.Navigator>
      </NavigationContainer>
    </SafeAreaProvider>
  );
}

import { Text } from 'react-native';

function TabIcon({ label, color }: { label: string; color: string }) {
  return <Text style={{ color, fontSize: 20 }}>{label}</Text>;
}
