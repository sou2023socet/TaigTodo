export interface SocialSignupDetails {
  emailAddress: string;
  name: string;
  suggestedUsername: string;
}

export interface SocialSignupContext extends SocialSignupDetails {
  signupToken: string;
}

export interface SocialSignupRequest {
  signupToken: string;
  username: string;
  tenantId: string;
  password: string;
  captchaToken: string;
}
