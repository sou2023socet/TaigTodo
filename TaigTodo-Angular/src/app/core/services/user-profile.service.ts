import { Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { ApiService } from './api.service';
import { UserProfile } from '../models/user-profile.interface';

@Injectable({ providedIn: 'root' })
export class UserProfileService {
  constructor(private apiService: ApiService) {}

  getProfile(): Observable<UserProfile> {
    return this.apiService.get<UserProfile>('/users/me/profile').pipe(map(response => response.data!));
  }

  updateProfile(profile: Pick<UserProfile, 'name' | 'emailAddress'>): Observable<UserProfile> {
    return this.apiService.put<UserProfile>('/users/me/profile', profile).pipe(map(response => response.data!));
  }

  uploadAvatar(file: File): Observable<UserProfile> {
    const formData = new FormData();
    formData.append('file', file);
    return this.apiService.postFormData<UserProfile>('/users/me/avatar', formData).pipe(map(response => response.data!));
  }

  removeAvatar(): Observable<UserProfile> {
    return this.apiService.delete<UserProfile>('/users/me/avatar').pipe(map(response => response.data!));
  }
}
