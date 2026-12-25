import { Component, OnInit, signal } from '@angular/core';
import { NgIf } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { UserProfile } from '../../core/models/user-profile.interface';
import { UserProfileService } from '../../core/services/user-profile.service';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { LoadingSkeletonComponent } from '../../shared/components/loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { AlertMessageComponent } from '../../shared/components/alert-message/alert-message.component';

@Component({
  selector: 'app-profile-settings',
  standalone: true,
  imports: [NgIf, FormsModule, ConfirmDialogComponent, LoadingSkeletonComponent, AlertMessageComponent],
  templateUrl: './profile-settings.component.html',
  styleUrl: './profile-settings.component.css'
})
export class ProfileSettingsComponent implements OnInit {
  readonly messages = APP_MESSAGES;
  profile = signal<UserProfile | null>(null);
  loading = signal(true);
  saving = signal(false);
  changingPassword = signal(false);
  error = signal<string | null>(null);
  passwordError = signal<string | null>(null);
  confirmation = signal(false);
  form = { name: '', emailAddress: '' };
  passwordForm = { currentPassword: '', newPassword: '', confirmPassword: '' };

  constructor(
    private profileService: UserProfileService,
    private authService: AuthService,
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
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadProfile));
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
        this.toastService.show(APP_MESSAGES.alerts.profileUpdated);
      },
      error: err => {
        this.saving.set(false);
        this.toastService.show(getUserFacingError(err, APP_MESSAGES.errors.updateProfile), 'error');
      }
    });
  }

  changePassword(): void {
    if (this.changingPassword()) return;
    this.passwordError.set(null);
    const { currentPassword, newPassword, confirmPassword } = this.passwordForm;
    if (!currentPassword) {
      this.passwordError.set('Enter your current password.');
      return;
    }
    if (!/^(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,128}$/.test(newPassword)) {
      this.passwordError.set('Use 8-128 characters with uppercase, lowercase, a number, and a symbol.');
      return;
    }
    if (newPassword !== confirmPassword) {
      this.passwordError.set('The new passwords do not match.');
      return;
    }

    this.changingPassword.set(true);
    this.authService.changePassword(currentPassword, newPassword).subscribe({
      next: () => {
        this.passwordForm = { currentPassword: '', newPassword: '', confirmPassword: '' };
        this.changingPassword.set(false);
        this.toastService.show('Password changed successfully.');
      },
      error: err => {
        this.changingPassword.set(false);
        this.passwordError.set(getUserFacingError(err, 'Unable to change your password.'));
      }
    });
  }

  upload(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    if (!['image/png', 'image/jpeg'].includes(file.type) || file.size > 2 * 1024 * 1024) {
      this.toastService.show(APP_MESSAGES.errors.invalidImage, 'error');
      input.value = '';
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.profileService.uploadAvatar(file).subscribe({
      next: profile => {
        this.profile.set(profile);
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.profileImageUpdated);
        input.value = '';
      },
      error: err => {
        this.saving.set(false);
        this.toastService.show(getUserFacingError(err, APP_MESSAGES.errors.uploadProfileImage), 'error');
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
        this.toastService.show(APP_MESSAGES.alerts.profileImageRemoved);
      },
      error: err => {
        this.saving.set(false);
        this.toastService.show(getUserFacingError(err, APP_MESSAGES.errors.removeProfileImage), 'error');
      }
    });
  }
}
