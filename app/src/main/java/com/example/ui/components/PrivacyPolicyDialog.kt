package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.rememberAppStrings

internal const val PRIVACY_CONTACT_EMAIL = "zenthionixhelp@gmail.com"

private data class PolicySection(
    val title: String,
    val body: String,
)

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val sections = policySectionsForLanguage(strings.isBangla)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = strings.privacyPolicyTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("privacy_policy_content"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                sections.forEach { section ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (strings.isBangla) {
                            "সহায়তা ও প্রাইভেসি যোগাযোগ: $PRIVACY_CONTACT_EMAIL"
                        } else {
                            "Privacy & support contact: $PRIVACY_CONTACT_EMAIL"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("privacy_policy_close_button"),
            ) {
                Text(strings.okLabel)
            }
        },
    )
}

private fun policySectionsForLanguage(isBangla: Boolean): List<PolicySection> {
    return if (isBangla) {
        listOf(
            PolicySection(
                title = "১. অ্যাকাউন্ট ও পরিচয় তথ্য",
                body = "FaizoWorld গুগল সাইন-ইন (Gmail), প্রদর্শিত নাম এবং আপনার দেওয়া +880 মোবাইল নাম্বার ব্যবহার করে বন্ধু খুঁজতে ও চ্যাট সংযোগ করতে। কোন SMS OTP সংগ্রহ করা হয় না।",
            ),
            PolicySection(
                title = "২. মেসেজ, মিডিয়া ও লাইভ কল",
                body = "আপনার চ্যাট, গ্রুপ, ভয়েস নোট, ছবি, ভিডিও এবং PDF ফাইল শুধুমাত্র নির্দিষ্ট কথোপকথনের সদস্যদের সাথেই Google Firebase Firestore ও Storage-এর মাধ্যমে শেয়ার হয়। ভয়েস ও ভিডিও কল WebRTC দিয়ে সরাসরি চলে।",
            ),
            PolicySection(
                title = "৩. ঐচ্ছিক AI সহায়তা",
                body = "অনুবাদ, Banglish উন্নতি, স্মার্ট রিপ্লাই বা চ্যাট মুড ফিচার শুধু আপনি ট্যাপ করলেই সক্রিয় হয়। ব্যাকগ্রাউন্ডে কোনো চ্যাট নজরদারি করা হয় না।",
            ),
            PolicySection(
                title = "৪. ন্যূনতম ডিভাইস অনুমতি",
                body = "গ্যালারি বা ফাইল বাছাই করতে Android Photo Picker ও সিস্টেম ফাইল পিকার ব্যবহার করা হয়—কোনো সম্পূর্ণ স্টোরেজ অনুমতি চাওয়া হয় না। ক্যামেরা, মাইক্রোফোন, ব্লুটুথ ও নোটিফিকেশন শুধু প্রয়োজন হলেই চাওয়া হয়।",
            ),
            PolicySection(
                title = "৫. নিয়ন্ত্রণ ও অ্যাকাউন্ট ডিলিট",
                body = "আপনি প্রোফাইল থেকে অনলাইন স্ট্যাটাস লুকাতে, যেকোনো ইউজার ব্লক বা রিপোর্ট করতে এবং স্থায়ীভাবে নিজের অ্যাকাউন্ট ও প্রোফাইল ডেটা ডিলিট করতে পারবেন।",
            ),
        )
    } else {
        listOf(
            PolicySection(
                title = "1. Account & Identity",
                body = "FaizoWorld uses Google Sign-In (Gmail), your display name, and your optional +880 mobile number so trusted contacts can find and message you. No SMS OTP is collected.",
            ),
            PolicySection(
                title = "2. Messaging, Media & Calls",
                body = "Messages, groups, photos, voice notes, videos, and PDFs are stored securely in Google Firebase Firestore and Storage, restricted strictly to conversation members. Voice and video calls connect via WebRTC.",
            ),
            PolicySection(
                title = "3. Optional On-Demand AI",
                body = "Translation, Banglish refinement, smart replies, and chat mood detection run only when explicitly triggered by you.",
            ),
            PolicySection(
                title = "4. Least-Privilege Permissions",
                body = "Media selection uses the zero-permission Android Photo Picker and system file picker. Camera, microphone, Bluetooth audio, and notification permissions are requested only for the features you invoke.",
            ),
            PolicySection(
                title = "5. Safety & Data Deletion",
                body = "You can hide your online status, mute chats, block or report abusive users/messages, and permanently delete your FaizoWorld account and profile data anytime in Profile.",
            ),
        )
    }
}
