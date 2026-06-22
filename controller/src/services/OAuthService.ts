import { Platform } from 'react-native';

export interface EventsUser {
  id: string;
  name: string;
  email: string;
  image?: string;
}

export class OAuthService {
  private baseUrl: string;
  private authToken: string | null = null;
  private user: EventsUser | null = null;

  constructor(baseUrl: string = 'https://events.lovemusic.asia') {
    this.baseUrl = baseUrl;
  }

  getBaseUrl(): string {
    return this.baseUrl;
  }

  setBaseUrl(url: string) {
    this.baseUrl = url;
  }

  getLoginUrl(): string {
    return `${this.baseUrl}/api/auth/sign-in/social`;
  }

  getCallbackUrl(): string {
    return `${this.baseUrl}/api/auth/callback`;
  }

  async getSession(): Promise<EventsUser | null> {
    if (!this.authToken) return null;
    try {
      const res = await fetch(`${this.baseUrl}/api/auth/get-session`, {
        headers: { Cookie: `better-auth.session_token=${this.authToken}` },
      });
      if (!res.ok) return null;
      const data = await res.json();
      if (data?.user) {
        this.user = data.user;
        return data.user;
      }
      return null;
    } catch {
      return null;
    }
  }

  setAuthToken(token: string) {
    this.authToken = token;
  }

  getAuthToken(): string | null {
    return this.authToken;
  }

  isAuthenticated(): boolean {
    return this.authToken !== null && this.user !== null;
  }

  getUser(): EventsUser | null {
    return this.user;
  }

  setUser(user: EventsUser | null) {
    this.user = user;
  }

  getAuthHeaders(): Record<string, string> {
    if (!this.authToken) return {};
    return { Cookie: `better-auth.session_token=${this.authToken}` };
  }

  async logout() {
    this.authToken = null;
    this.user = null;
  }
}

export const oauthService = new OAuthService();
