import { OAuthService } from './OAuthService';

export interface EventListItem {
  type?: 'item';
  name: string;
  desName: string;
}

export interface EventSection {
  type: 'section';
  title: string;
}

export type EventEntry = EventListItem | EventSection;

export interface EventUserList {
  id: string;
  eventId: string;
  title: string;
  lock: boolean;
  isPublic: boolean;
  data: EventEntry[];
  expiredAt: string;
  createdAt: string;
}

export class EventsAPIService {
  constructor(private oauth: OAuthService, private baseUrl: string) {}

  async getMyEvents(): Promise<EventUserList[]> {
    const res = await fetch(`${this.baseUrl}/api/admin/events`, {
      headers: this.oauth.getAuthHeaders(),
    });
    if (!res.ok) return [];
    return res.json();
  }

  async getEvent(eventId: string): Promise<EventUserList | null> {
    const res = await fetch(`${this.baseUrl}/api/admin/events/${eventId}`, {
      headers: this.oauth.getAuthHeaders(),
    });
    if (!res.ok) return null;
    return res.json();
  }
}
