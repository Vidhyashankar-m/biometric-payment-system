import { z } from 'zod';

export const registerSchema = z.object({
  name: z
    .string()
    .trim()
    .min(2, 'Full name must be at least 2 characters.')
    .max(100, 'Full name must not exceed 100 characters.'),
  email: z
    .string()
    .trim()
    .email('Enter a valid email address.')
    .max(150, 'Email must not exceed 150 characters.'),
  biometricTemplate: z
    .string()
    .trim()
    .min(3, 'Simulated fingerprint ID must be at least 3 characters.')
    .max(128, 'Simulated fingerprint ID is too long.'),
});

export const loginSchema = z.object({
  identifier: z.string().trim().min(1, 'Enter your registered email or User ID.'),
  biometricTemplate: z.string().trim().min(1, 'Provide your simulated biometric input.'),
});

export const linkAccountSchema = z.object({
  bankName: z
    .string()
    .trim()
    .min(2, 'Bank name is required.')
    .max(100, 'Bank name must not exceed 100 characters.'),
  accountHolder: z
    .string()
    .trim()
    .min(2, 'Account holder name is required.')
    .max(100, 'Account holder name must not exceed 100 characters.'),
  last4Digits: z
    .string()
    .trim()
    .regex(/^[0-9]{4}$/, 'Enter exactly 4 numeric digits.'),
  initialBalance: z
    .string()
    .trim()
    .refine((val) => val !== '' && !Number.isNaN(Number(val)), 'Enter a valid numeric balance.')
    .refine((val) => Number(val) >= 0, 'Initial balance cannot be negative.')
    .refine((val) => /^\d+(\.\d{1,2})?$/.test(val), 'At most 2 decimal places allowed.')
    .refine((val) => Number(val) <= 99999999.99, 'Exceeds maximum DECIMAL(10,2) balance.'),
  upiPin: z
    .string()
    .regex(/^[0-9]{4,6}$/, 'Simulated UPI PIN must be 4 to 6 numeric digits.'),
});

export function validatePaymentAmountString(val: string): string | null {
  const trimmed = val.trim();
  if (!trimmed) return 'Payment amount is required.';
  if (!/^\d+(\.\d{1,2})?$/.test(trimmed)) {
    return 'Enter a valid positive amount with at most 2 decimal places.';
  }
  const num = Number(trimmed);
  if (Number.isNaN(num) || num <= 0) return 'Amount must be greater than ₹0.00.';
  if (num > 99999999.99) return 'Amount exceeds the maximum supported value (₹9,99,99,999.99).';
  return null;
}
