import { User, UserPrivacy } from '@prisma/client';

export interface PrivateUserView {
  id: string;
  email: string;
  username: string;
  displayName: string;
  bio: string | null;
  avatarInitials: string;
  createdAt: Date;
}

export interface PublicUserView {
  id: string;
  username: string;
  displayName: string;
  avatarInitials: string;
  bio: string | null;
}

export interface MinimalUserView {
  id: string;
  username: string;
  displayName: string;
  avatarInitials: string;
}

export function toPrivateUser(user: User): PrivateUserView {
  return {
    id: user.id,
    email: user.email,
    username: user.username,
    displayName: user.displayName,
    bio: user.bio,
    avatarInitials: user.avatarInitials,
    createdAt: user.createdAt,
  };
}

export function toMinimalUser(user: {
  id: string;
  username: string;
  displayName: string;
  avatarInitials: string;
}): MinimalUserView {
  return {
    id: user.id,
    username: user.username,
    displayName: user.displayName,
    avatarInitials: user.avatarInitials,
  };
}

export function toPublicUser(user: User, privacy?: UserPrivacy | null): PublicUserView {
  return {
    id: user.id,
    username: user.username,
    displayName: user.displayName,
    avatarInitials: user.avatarInitials,
    bio: privacy?.showBio ? user.bio : null,
  };
}

export function toPrivacyView(privacy: UserPrivacy | null | undefined) {
  return {
    discoverable: privacy?.discoverable ?? true,
    showBio: privacy?.showBio ?? false,
    allowRequests: privacy?.allowRequests ?? true,
  };
}

export function initialsFromName(name: string): string {
  const words = name
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (words.length === 0) return '?';
  const letters = words
    .slice(0, 2)
    .map((w) => w[0]!.toUpperCase())
    .join('');
  return letters;
}
