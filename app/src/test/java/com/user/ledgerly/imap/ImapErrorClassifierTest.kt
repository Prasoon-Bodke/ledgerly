package com.user.ledgerly.imap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.mail.AuthenticationFailedException
import javax.mail.MessagingException

class ImapErrorClassifierTest {

    @Test
    fun classifiesWrongPassword() {
        val error = ImapErrorClassifier.classify(
            AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials")
        )
        assertTrue(error is ImapError.WrongPassword)
        assertEquals(ImapErrorReason.WRONG_PASSWORD, error.reason)
    }

    @Test
    fun classifiesWorkspaceAppPasswordBlocked() {
        val error1 = ImapErrorClassifier.classify(
            AuthenticationFailedException("Application-specific password required")
        )
        assertTrue(error1 is ImapError.WorkspaceAppPasswordBlocked)
        assertEquals(ImapErrorReason.WORKSPACE_APP_PASSWORD_BLOCKED, error1.reason)

        val error2 = ImapErrorClassifier.classify(
            MessagingException("Please turn on less secure apps")
        )
        assertTrue(error2 is ImapError.WorkspaceAppPasswordBlocked)
        assertEquals(ImapErrorReason.WORKSPACE_APP_PASSWORD_BLOCKED, error2.reason)
    }

    @Test
    fun classifiesImapDisabled() {
        val error = ImapErrorClassifier.classify(
            MessagingException("IMAP access is disabled for your account")
        )
        assertTrue(error is ImapError.ImapDisabled)
        assertEquals(ImapErrorReason.IMAP_DISABLED, error.reason)
    }

    @Test
    fun classifiesNoNetwork() {
        val error = ImapErrorClassifier.classify(
            MessagingException("Couldn't connect to host", UnknownHostException("imap.gmail.com"))
        )
        assertTrue(error is ImapError.NoNetwork)
        assertEquals(ImapErrorReason.NO_NETWORK, error.reason)
    }

    @Test
    fun classifiesNoInternetPermission() {
        val error = ImapErrorClassifier.classify(
            SecurityException("Permission denied (missing INTERNET permission?)")
        )
        assertTrue(error is ImapError.NoInternetPermission)
        assertEquals(ImapErrorReason.NO_INTERNET_PERMISSION, error.reason)
    }

    @Test
    fun classifiesTimeout() {
        val error = ImapErrorClassifier.classify(
            MessagingException("Connect timed out", SocketTimeoutException("Read timed out"))
        )
        assertTrue(error is ImapError.Timeout)
        assertEquals(ImapErrorReason.TIMEOUT, error.reason)
    }

    @Test
    fun classifiesUnknown() {
        val error = ImapErrorClassifier.classify(IllegalStateException("Unexpected state"))
        assertTrue(error is ImapError.Unknown)
        assertEquals(ImapErrorReason.UNKNOWN, error.reason)
    }
}
