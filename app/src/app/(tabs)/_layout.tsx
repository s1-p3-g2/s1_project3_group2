import { Tabs } from 'expo-router';

export default function AppTabs() {
  return (
    <Tabs screenOptions={{ headerShown: false }}>
      <Tabs.Screen name="index" options={{ title: 'Home' }} />
      <Tabs.Screen name="explore" options={{ title: 'Explore' }} />
      <Tabs.Screen name="ratings" options={{ title: 'Ratings' }} />
      <Tabs.Screen name="login" options={{ title: 'Login' }} />
    </Tabs>
  );
}

// import AppTabs from '@/components/app-tabs';
//
// export const unstable_settings = {
//   initialRouteName: 'index',
// };
//
// export default function TabsLayout() {
//   return <AppTabs />;
// }
