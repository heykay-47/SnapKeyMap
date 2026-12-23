package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.LearnResult
import com.heykay.snapkeymap.LearnedKey
import com.heykay.snapkeymap.TeachingFailure
import com.heykay.snapkeymap.TeachingState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeachingLeaveTest {
    private val found = LearnResult.KeyEventFound(LearnedKey(142, 88))

    @Test fun leavingDuringAnUnsavedRunLosesProgress() {
        listOf(
            TeachingState.Capturing,
            TeachingState.Candidate(found),
            TeachingState.Checking(found, 0),
            TeachingState.Ready(found),
            TeachingState.SaveFailed(found),
        ).forEach { assertTrue("$it", it.losesProgressOnLeave) }
    }

    @Test fun leavingBeforeStartOrAfterAFailureLosesNothing() {
        listOf(null, TeachingState.Closed, TeachingState.Failed(TeachingFailure.NOT_FOUND))
            .forEach { assertFalse("$it", it.losesProgressOnLeave) }
    }
}
