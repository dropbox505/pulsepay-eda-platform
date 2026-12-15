import { z } from 'zod';

// Phone number regex: +1234567890 format (+ followed by 7-15 digits)
const phoneRegex = /^\+[1-9]\d{6,14}$/;

// National ID regex
const nationalIdRegex = /^[A-Z0-9]{5,20}$/i;

export const loginSchema = z.object({
  phone: z
    .string()
    .min(1, 'Phone number is required')
    .regex(phoneRegex, 'Phone must be in format +1234567890'),
});

export const otpSchema = z.object({
  phone: z
    .string()
    .min(1, 'Phone number is required')
    .regex(phoneRegex, 'Phone must be in format +1234567890'),
  otp: z
    .string()
    .length(6, 'OTP must be exactly 6 digits')
    .regex(/^\d{6}$/, 'OTP must contain only digits'),
});

export const registerStep1Schema = z.object({
  firstName: z
    .string()
    .min(2, 'First name must be at least 2 characters')
    .max(50, 'First name must be less than 50 characters')
    .regex(/^[a-zA-Z\s'-]+$/, 'First name can only contain letters, spaces, hyphens and apostrophes'),
  lastName: z
    .string()
    .min(2, 'Last name must be at least 2 characters')
    .max(50, 'Last name must be less than 50 characters')
    .regex(/^[a-zA-Z\s'-]+$/, 'Last name can only contain letters, spaces, hyphens and apostrophes'),
  email: z
    .string()
    .min(1, 'Email is required')
    .email('Invalid email address')
    .max(100, 'Email must be less than 100 characters'),
  dateOfBirth: z
    .string()
    .min(1, 'Date of birth is required')
    .refine((date) => {
      const dob = new Date(date);
      const today = new Date();
      const age = today.getFullYear() - dob.getFullYear();
      return !isNaN(dob.getTime()) && dob < today && age >= 18;
    }, 'Must be at least 18 years old and date must be in the past'),
});

export const registerStep2Schema = z.object({
  phone: z
    .string()
    .min(1, 'Phone number is required')
    .regex(phoneRegex, 'Phone must be in format +1234567890'),
  password: z
    .string()
    .min(8, 'Must be at least 8 characters')
    .max(128, 'Password must be less than 128 characters')
    .regex(/[A-Z]/, 'Must contain an uppercase letter')
    .regex(/[a-z]/, 'Must contain a lowercase letter')
    .regex(/\d/, 'Must contain a number')
    .regex(/[@$!%*?&]/, 'Must contain a special character (@$!%*?&)'),
  nationalId: z
    .string()
    .min(5, 'National ID must be at least 5 characters')
    .max(20, 'National ID must be less than 20 characters')
    .regex(nationalIdRegex, 'National ID contains invalid characters'),
  address: z
    .string()
    .min(10, 'Address must be at least 10 characters')
    .max(200, 'Address must be less than 200 characters'),
});

export const registerSchema = registerStep1Schema.merge(registerStep2Schema);

export type RegisterStep1Data = z.infer<typeof registerStep1Schema>;
export type RegisterStep2Data = z.infer<typeof registerStep2Schema>;
export type RegisterFormData = z.infer<typeof registerSchema>;

export const openAccountSchema = z.object({
  accountType: z.enum(['SAVINGS', 'CHECKING', 'CURRENT'], {
    errorMap: () => ({ message: 'Please select an account type' }),
  }),
  initialDeposit: z
    .number({
      invalid_type_error: 'Initial deposit must be a number',
      required_error: 'Initial deposit is required',
    })
    .min(100, 'Minimum initial deposit is $100')
    .max(1000000, 'Maximum initial deposit is $1,000,000'),
  currency: z
    .string()
    .min(3, 'Currency is required')
    .max(3, 'Currency must be 3 characters'),
  termsAccepted: z
    .boolean()
    .refine((val) => val === true, 'You must accept the terms and conditions'),
});

export type OpenAccountFormData = z.infer<typeof openAccountSchema>;

export const profileUpdateSchema = z.object({
  firstName: z
    .string()
    .min(2, 'First name must be at least 2 characters')
    .max(50, 'First name must be less than 50 characters'),
  lastName: z
    .string()
    .min(2, 'Last name must be at least 2 characters')
    .max(50, 'Last name must be less than 50 characters'),
  email: z.string().email('Invalid email address'),
  address: z.string().min(10, 'Address must be at least 10 characters').optional(),
});

export type ProfileUpdateData = z.infer<typeof profileUpdateSchema>;
