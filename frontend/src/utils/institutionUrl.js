export const SUBDOMAIN_REGEX = /^[a-z0-9](?:[a-z0-9-]{1,61}[a-z0-9])$/;

export function sanitizeSubdomain(raw) {
  const lowered = (raw || '').toLowerCase();
  const sanitized = lowered.replace(/[^a-z0-9-]/g, '').slice(0, 63);
  return {
    sanitized,
    hadInvalidChars: lowered.slice(0, 63) !== sanitized || lowered !== lowered.replace(/[^a-z0-9-]/g, ''),
  };
}

export function validateSubdomain(value) {
  if (!value) {
    return { isValid: false, error: '' };
  }
  if (value.startsWith('-') || value.endsWith('-')) {
    return { isValid: false, error: 'Subdomain cannot start or end with a hyphen (-).' };
  }
  if (value.includes('--')) {
    return { isValid: false, error: 'Subdomain cannot contain consecutive hyphens (--).' };
  }
  if (value.length < 3) {
    return {
      isValid: false,
      error: 'Enter at least 3 characters using lowercase letters, numbers, or hyphens.',
    };
  }
  if (value.length > 63) {
    return { isValid: false, error: 'Subdomain cannot exceed 63 characters.' };
  }
  if (!SUBDOMAIN_REGEX.test(value)) {
    return {
      isValid: false,
      error: 'Use only lowercase letters (a-z), numbers (0-9), and hyphens (-).',
    };
  }
  return { isValid: true, error: '' };
}

export function buildInstitutionUrl(subdomain) {
  const clean = (subdomain || '').trim().toLowerCase();
  return clean ? `https://${clean}.smartattend.com` : '';
}
