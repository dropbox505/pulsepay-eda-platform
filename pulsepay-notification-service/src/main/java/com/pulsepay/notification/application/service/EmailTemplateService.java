package com.pulsepay.notification.application.service;

import org.springframework.stereotype.Service;

/**
 * Service that builds branded HTML email templates for various notification scenarios in PulsePay.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
public class EmailTemplateService {

    /**
     * Builds a full HTML welcome email for a newly opened account.
     */
    public String buildAccountWelcomeEmail(String customerName, String accountNumber) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8"/>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                    <title>Welcome to PulsePay</title>
                    <style>
                        body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0; }
                        .container { max-width: 600px; margin: 30px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }
                        .header { background-color: #0056b3; color: #ffffff; padding: 30px 40px; text-align: center; }
                        .header h1 { margin: 0; font-size: 24px; }
                        .body { padding: 30px 40px; color: #333333; line-height: 1.6; }
                        .body h2 { color: #0056b3; }
                        .info-box { background-color: #e9f0fb; border-left: 4px solid #0056b3; padding: 15px 20px; margin: 20px 0; border-radius: 4px; }
                        .footer { background-color: #f9f9f9; text-align: center; padding: 20px; font-size: 12px; color: #888888; }
                        .btn { display: inline-block; background-color: #0056b3; color: #ffffff; padding: 12px 24px; border-radius: 4px; text-decoration: none; margin-top: 20px; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>Welcome to PulsePay</h1>
                        </div>
                        <div class="body">
                            <h2>Dear %s,</h2>
                            <p>Congratulations! Your account has been successfully opened. We are thrilled to have you as a valued customer of PulsePay.</p>
                            <div class="info-box">
                                <strong>Your Account Details:</strong><br/>
                                <strong>Account Number:</strong> %s<br/>
                                <strong>Status:</strong> Pending KYC Verification
                            </div>
                            <p>Your account is now pending KYC verification. You will receive another notification once the verification process is complete.</p>
                            <p>If you have any questions, please do not hesitate to contact our customer support team.</p>
                            <p>Thank you for choosing PulsePay.</p>
                            <p>Best regards,<br/><strong>PulsePay Team</strong></p>
                        </div>
                        <div class="footer">
                            &copy; 2024 PulsePay. All rights reserved. | This is an automated message, please do not reply.
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(customerName, accountNumber);
    }

    /**
     * Builds an HTML email confirming KYC approval.
     */
    public String buildKycApprovedEmail(String customerName) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8"/>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                    <title>KYC Verification Successful</title>
                    <style>
                        body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0; }
                        .container { max-width: 600px; margin: 30px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }
                        .header { background-color: #28a745; color: #ffffff; padding: 30px 40px; text-align: center; }
                        .header h1 { margin: 0; font-size: 24px; }
                        .body { padding: 30px 40px; color: #333333; line-height: 1.6; }
                        .body h2 { color: #28a745; }
                        .success-box { background-color: #d4edda; border-left: 4px solid #28a745; padding: 15px 20px; margin: 20px 0; border-radius: 4px; }
                        .footer { background-color: #f9f9f9; text-align: center; padding: 20px; font-size: 12px; color: #888888; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>KYC Verification Successful</h1>
                        </div>
                        <div class="body">
                            <h2>Dear %s,</h2>
                            <div class="success-box">
                                <strong>Your KYC verification has been successfully completed!</strong>
                            </div>
                            <p>We are pleased to inform you that your Know Your Customer (KYC) verification has been approved. Your account is now fully activated and ready for use.</p>
                            <p>You can now enjoy all the features of PulsePay including:</p>
                            <ul>
                                <li>Online transfers and payments</li>
                                <li>Mobile banking access</li>
                                <li>International transactions</li>
                                <li>Investment and savings products</li>
                            </ul>
                            <p>Thank you for your cooperation during the verification process.</p>
                            <p>Best regards,<br/><strong>PulsePay Team</strong></p>
                        </div>
                        <div class="footer">
                            &copy; 2024 PulsePay. All rights reserved. | This is an automated message, please do not reply.
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(customerName);
    }

    /**
     * Builds an HTML email informing about KYC rejection.
     */
    public String buildKycRejectedEmail(String customerName, String reason) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8"/>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                    <title>KYC Verification Failed</title>
                    <style>
                        body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0; }
                        .container { max-width: 600px; margin: 30px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }
                        .header { background-color: #dc3545; color: #ffffff; padding: 30px 40px; text-align: center; }
                        .header h1 { margin: 0; font-size: 24px; }
                        .body { padding: 30px 40px; color: #333333; line-height: 1.6; }
                        .body h2 { color: #dc3545; }
                        .error-box { background-color: #f8d7da; border-left: 4px solid #dc3545; padding: 15px 20px; margin: 20px 0; border-radius: 4px; }
                        .footer { background-color: #f9f9f9; text-align: center; padding: 20px; font-size: 12px; color: #888888; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>KYC Verification Failed</h1>
                        </div>
                        <div class="body">
                            <h2>Dear %s,</h2>
                            <p>We regret to inform you that your KYC verification could not be completed successfully.</p>
                            <div class="error-box">
                                <strong>Reason for Rejection:</strong><br/>
                                %s
                            </div>
                            <p>To resolve this issue, please take one of the following steps:</p>
                            <ul>
                                <li>Visit your nearest branch with valid identity documents</li>
                                <li>Upload clearer document images through our mobile app</li>
                                <li>Contact our customer support for guidance</li>
                            </ul>
                            <p>Our support team is available 24/7 to assist you.</p>
                            <p>We apologize for any inconvenience caused.</p>
                            <p>Best regards,<br/><strong>PulsePay Team</strong></p>
                        </div>
                        <div class="footer">
                            &copy; 2024 PulsePay. All rights reserved. | This is an automated message, please do not reply.
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(customerName, reason);
    }

    /**
     * Builds an HTML fraud alert email.
     */
    public String buildFraudAlertEmail(String customerName, String accountId) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8"/>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                    <title>URGENT: Fraud Alert</title>
                    <style>
                        body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0; }
                        .container { max-width: 600px; margin: 30px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }
                        .header { background-color: #ff6600; color: #ffffff; padding: 30px 40px; text-align: center; }
                        .header h1 { margin: 0; font-size: 24px; }
                        .body { padding: 30px 40px; color: #333333; line-height: 1.6; }
                        .body h2 { color: #ff6600; }
                        .alert-box { background-color: #fff3cd; border-left: 4px solid #ff6600; padding: 15px 20px; margin: 20px 0; border-radius: 4px; font-weight: bold; }
                        .action-required { background-color: #f8d7da; border: 1px solid #dc3545; padding: 15px 20px; margin: 20px 0; border-radius: 4px; }
                        .footer { background-color: #f9f9f9; text-align: center; padding: 20px; font-size: 12px; color: #888888; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>URGENT: Account Security Alert</h1>
                        </div>
                        <div class="body">
                            <h2>Dear Customer %s,</h2>
                            <div class="alert-box">
                                URGENT: Your account has been flagged for suspicious activity.
                            </div>
                            <p>Our fraud detection system has identified potentially fraudulent activity on your account.</p>
                            <div class="action-required">
                                <strong>Account ID:</strong> %s<br/>
                                <strong>Status:</strong> SUSPENDED - Pending Investigation<br/>
                                <strong>Action Required:</strong> Immediate verification required
                            </div>
                            <p><strong>Immediate steps to take:</strong></p>
                            <ul>
                                <li>Call our fraud hotline immediately: 1-800-FRAUD-00</li>
                                <li>Do NOT share your OTP or PIN with anyone</li>
                                <li>Log in to verify your recent transactions</li>
                                <li>Report any unauthorized transactions</li>
                            </ul>
                            <p>Your account access has been temporarily restricted to protect your funds. Please contact us immediately to restore access.</p>
                            <p>If you recognize all recent account activity, please call us to clear this alert.</p>
                            <p>Best regards,<br/><strong>PulsePay Security Team</strong></p>
                        </div>
                        <div class="footer">
                            &copy; 2024 PulsePay. All rights reserved. | This is an automated security alert.
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(customerName, accountId);
    }

    /**
     * Builds a generic HTML email wrapper for any subject and message.
     */
    public String buildGenericEmail(String subject, String message) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8"/>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                    <title>%s</title>
                    <style>
                        body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0; }
                        .container { max-width: 600px; margin: 30px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }
                        .header { background-color: #0056b3; color: #ffffff; padding: 30px 40px; text-align: center; }
                        .header h1 { margin: 0; font-size: 24px; }
                        .body { padding: 30px 40px; color: #333333; line-height: 1.6; }
                        .footer { background-color: #f9f9f9; text-align: center; padding: 20px; font-size: 12px; color: #888888; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>%s</h1>
                        </div>
                        <div class="body">
                            <p>%s</p>
                            <p>Best regards,<br/><strong>PulsePay Team</strong></p>
                        </div>
                        <div class="footer">
                            &copy; 2024 PulsePay. All rights reserved. | This is an automated message, please do not reply.
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(subject, subject, message);
    }
}
