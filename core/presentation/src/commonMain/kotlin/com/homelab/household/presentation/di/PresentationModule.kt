package com.homelab.household.presentation.di

import com.homelab.household.domain.repository.SecretUnlockRepository
import com.homelab.household.domain.secret.SecretLockController
import com.homelab.household.presentation.calendarchoose.CalendarChooseViewModel
import com.homelab.household.presentation.calendarconnect.CalendarConnectViewModel
import com.homelab.household.presentation.changepin.ChangePinViewModel
import com.homelab.household.presentation.chats.ChatsViewModel
import com.homelab.household.presentation.chatsession.ChatSessionViewModel
import com.homelab.household.presentation.dashboard.DashboardViewModel
import com.homelab.household.presentation.firstrun.FirstRunViewModel
import com.homelab.household.presentation.googlesignin.GoogleCalendarSignInViewModel
import com.homelab.household.presentation.invitecode.InviteCodeViewModel
import com.homelab.household.presentation.invitecreate.InviteCreateViewModel
import com.homelab.household.presentation.join.JoinViewModel
import com.homelab.household.presentation.launch.LaunchViewModel
import com.homelab.household.presentation.leavehousehold.LeaveHouseholdViewModel
import com.homelab.household.presentation.localnetwork.LocalNetworkViewModel
import com.homelab.household.presentation.members.MembersViewModel
import com.homelab.household.presentation.memories.ChangesToCheckViewModel
import com.homelab.household.presentation.memories.LookedOverViewModel
import com.homelab.household.presentation.memories.MemoriesViewModel
import com.homelab.household.presentation.pinapprove.PinApproveViewModel
import com.homelab.household.presentation.pinentry.PinEntryViewModel
import com.homelab.household.presentation.pinforgot.PinForgotViewModel
import com.homelab.household.presentation.profile.ProfileViewModel
import com.homelab.household.presentation.profilepicker.ProfilePickerViewModel
import com.homelab.household.presentation.removemember.RemoveMemberViewModel
import com.homelab.household.presentation.resetpin.NewPinViewModel
import com.homelab.household.presentation.resetpin.ResetCodeViewModel
import com.homelab.household.presentation.schedule.ScheduleViewModel
import com.homelab.household.presentation.secretunlock.SecretUnlockViewModel
import com.homelab.household.presentation.whenagentsact.WhenAgentsActViewModel
import org.koin.dsl.module

val presentationModule =
    module {
        factory {
            ChatSessionViewModel(
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                asksBeforeSecretOff = get(),
                stopAskingBeforeSecretOff = get(),
                onMemberInput = get<SecretLockController>()::onUserInput,
                secretLocks = get<SecretUnlockRepository>().locks,
                opensSecretChat = get<SecretUnlockRepository>()::opens,
            )
        }
        factory {
            ChatsViewModel(
                get(),
                lockSecretChats = get<SecretLockController>()::lockNow,
                secretLocks = get<SecretUnlockRepository>().locks,
                deviceTimeZone = get(),
            )
        }
        factory { SecretUnlockViewModel(get()) }
        factory { DashboardViewModel(get(), get(), get(), get()) }
        factory { LaunchViewModel(get(), get(), get()) }
        factory { LocalNetworkViewModel(get()) }
        factory { MemoriesViewModel(get(), get(), get(), get(), get(), get()) }
        factory { ChangesToCheckViewModel(get(), get(), get(), get(), get(), get()) }
        factory { LookedOverViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
        factory { FirstRunViewModel(get()) }
        factory { ProfilePickerViewModel(get()) }
        factory { InviteCodeViewModel(get()) }
        factory { ProfileViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
        factory { WhenAgentsActViewModel(get(), get()) }
        factory { MembersViewModel(get(), get()) }
        factory { ScheduleViewModel(get(), get(), get(), get(), get()) }
        factory { InviteCreateViewModel(get()) }
        factory { params -> PinApproveViewModel(member = params.get(), approvePinReset = get()) }
        factory { params -> PinForgotViewModel(member = params.get(), listMembers = get()) }
        factory { ResetCodeViewModel() }
        factory { params -> NewPinViewModel(code = params.get(), redeemPinReset = get()) }
        factory { ChangePinViewModel(get()) }
        factory { params -> CalendarConnectViewModel(provider = params.get(), connectCalendar = get()) }
        factory { GoogleCalendarSignInViewModel(startSignIn = get()) }
        factory { CalendarChooseViewModel(getCalendars = get(), pickCalendars = get()) }
        factory { params -> RemoveMemberViewModel(member = params.get(), removeMember = get()) }
        factory { LeaveHouseholdViewModel(get()) }
        factory { params ->
            JoinViewModel(preview = params.get(), code = params.get(), joinHousehold = get(), listMembers = get())
        }
        factory { params -> PinEntryViewModel(member = params.get(), loginUseCase = get()) }
    }
