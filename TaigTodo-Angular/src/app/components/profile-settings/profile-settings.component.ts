import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { UserProfile } from '../../models/user-profile.interface';
import { UserProfileService } from '../../services/user-profile.service';
import { ToastService } from '../../services/toast.service';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';

@Component({
  selector: 'app-profile-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ConfirmDialogComponent],
  templateUrl: './profile-settings.component.html'
})
export class ProfileSettingsComponent implements OnInit {
  profile = signal<UserProfile | null>(null);
  loading = signal(true);
  saving = signal(false);
  error = signal<string | null>(null);
  confirmation = signal(false);
  form = { name: '', emailAddress: '' };

  constructor(
    private profileService: UserProfileService,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.profileService.getProfile().subscribe({
      next: profile => {
        this.profile.set(profile);
        this.form = { name: profile.name, emailAddress: profile.emailAddress };
        this.loading.set(false);
        this.error.set(null);
      },
      error: err => {
        this.loading.set(false);
        this.error.set(err?.error?.message || 'Unable to load your profile.');
      }
    });
  }

  save(): void {
    if (this.saving()) return;
    this.saving.set(true);
    this.error.set(null);
    this.profileService.updateProfile({
      name: this.form.name.trim(),
      emailAddress: this.form.emailAddress.trim()
    }).subscribe({
      next: profile => {
        this.profile.set(profile);
        this.form = { name: profile.name, emailAddress: profile.emailAddress };
        this.saving.set(false);
        this.toastService.show('Profile updated.');
      },
      error: err => {
        this.saving.set(false);
        this.toastService.show(err?.error?.message || 'Unable to update your profile.', 'error');
      }
    });
  }

  upload(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    if (!['image/png', 'image/jpeg'].includes(file.type) || file.size > 2 * 1024 * 1024) {
      this.toastService.show('Choose a PNG or JPEG image smaller than 2 MB.', 'error');
      input.value = '';
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.profileService.uploadAvatar(file).subscribe({
      next: profile => {
        this.profile.set(profile);
        this.saving.set(false);
        this.toastService.show('Profile image updated.');
        input.value = '';
      },
      error: err => {
        this.saving.set(false);
        this.toastService.show(err?.error?.message || 'Unable to upload the profile image.', 'error');
        input.value = '';
      }
    });
  }

  removeAvatar(): void {
    if (this.saving() || !this.profile()?.avatarUrl) return;
    this.confirmation.set(true);
  }

  confirmRemoveAvatar(): void {
    if (this.saving() || !this.profile()?.avatarUrl) return;
    this.confirmation.set(false);
    this.saving.set(true);
    this.profileService.removeAvatar().subscribe({
      next: profile => {
        this.profile.set(profile);
        this.saving.set(false);
        this.toastService.show('Profile image removed.');
      },
      error: err => {
        this.saving.set(false);
        this.toastService.show(err?.error?.message || 'Unable to remove the profile image.', 'error');
      }
    });
  }
}
