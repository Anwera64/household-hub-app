package com.homelab.household.di

import com.homelab.household.domain.localnetwork.LocalNetworkGate
import com.homelab.household.domain.repository.AuthRepository
import com.homelab.household.domain.repository.HubEventsRepository
import com.homelab.household.domain.repository.SecretUnlockRepository
import com.homelab.household.domain.secret.AppSwitcherPrivacy
import com.homelab.household.domain.secret.SecretLockController
import com.homelab.household.domain.usecase.AnswerChangeUseCase
import com.homelab.household.domain.usecase.AnswerHeldFactUseCase
import com.homelab.household.domain.usecase.ApprovePinResetUseCase
import com.homelab.household.domain.usecase.ArchiveSessionUseCase
import com.homelab.household.domain.usecase.AsksBeforeSecretOffUseCase
import com.homelab.household.domain.usecase.ChangePinUseCase
import com.homelab.household.domain.usecase.CheckAuthStatusUseCase
import com.homelab.household.domain.usecase.CheckServerHealthUseCase
import com.homelab.household.domain.usecase.ConnectCalendarUseCase
import com.homelab.household.domain.usecase.CreateAgentUseCase
import com.homelab.household.domain.usecase.CreateInviteUseCase
import com.homelab.household.domain.usecase.CreateSessionUseCase
import com.homelab.household.domain.usecase.DecideToolProposalUseCase
import com.homelab.household.domain.usecase.DeclineSecretOfferUseCase
import com.homelab.household.domain.usecase.DeleteAgentUseCase
import com.homelab.household.domain.usecase.DeleteSessionUseCase
import com.homelab.household.domain.usecase.FirstRunOnboardUseCase
import com.homelab.household.domain.usecase.GetAgentUseCase
import com.homelab.household.domain.usecase.GetCalendarSourcesUseCase
import com.homelab.household.domain.usecase.GetCalendarUseCase
import com.homelab.household.domain.usecase.GetChangesToCheckUseCase
import com.homelab.household.domain.usecase.GetCurrentUserUseCase
import com.homelab.household.domain.usecase.GetHouseholdSpaceUseCase
import com.homelab.household.domain.usecase.GetHouseholdWeekUseCase
import com.homelab.household.domain.usecase.GetHubHostUseCase
import com.homelab.household.domain.usecase.GetLocalNetworkStatusUseCase
import com.homelab.household.domain.usecase.GetLookedOverUseCase
import com.homelab.household.domain.usecase.GetMemoryPageUseCase
import com.homelab.household.domain.usecase.GetPersonalSpaceUseCase
import com.homelab.household.domain.usecase.GetSessionUseCase
import com.homelab.household.domain.usecase.GetToolApprovalsUseCase
import com.homelab.household.domain.usecase.HasStoredSessionUseCase
import com.homelab.household.domain.usecase.JoinHouseholdUseCase
import com.homelab.household.domain.usecase.LeaveHouseholdUseCase
import com.homelab.household.domain.usecase.ListAgentsUseCase
import com.homelab.household.domain.usecase.ListHouseholdMembersUseCase
import com.homelab.household.domain.usecase.ListMembersUseCase
import com.homelab.household.domain.usecase.ListSessionsUseCase
import com.homelab.household.domain.usecase.LoginUseCase
import com.homelab.household.domain.usecase.LogoutUseCase
import com.homelab.household.domain.usecase.LookUpInviteUseCase
import com.homelab.household.domain.usecase.ObserveHubUnreachableUseCase
import com.homelab.household.domain.usecase.ObserveMessagesUseCase
import com.homelab.household.domain.usecase.ObserveServerStatusUseCase
import com.homelab.household.domain.usecase.ObserveSignedOutUseCase
import com.homelab.household.domain.usecase.PickCalendarsUseCase
import com.homelab.household.domain.usecase.RedeemPinResetUseCase
import com.homelab.household.domain.usecase.RegenerateAnswerUseCase
import com.homelab.household.domain.usecase.RemoveCalendarUseCase
import com.homelab.household.domain.usecase.RemoveMemberUseCase
import com.homelab.household.domain.usecase.RemoveMemoryUseCase
import com.homelab.household.domain.usecase.RenewSessionUseCase
import com.homelab.household.domain.usecase.RestoreAgentUseCase
import com.homelab.household.domain.usecase.RestoreChangeUseCase
import com.homelab.household.domain.usecase.RestoreMemoryUseCase
import com.homelab.household.domain.usecase.ResumeTurnUseCase
import com.homelab.household.domain.usecase.RetryMessageUseCase
import com.homelab.household.domain.usecase.SetToolApprovalUseCase
import com.homelab.household.domain.usecase.StartGoogleCalendarSignInUseCase
import com.homelab.household.domain.usecase.StopAskingBeforeSecretOffUseCase
import com.homelab.household.domain.usecase.StreamChatTurnUseCase
import com.homelab.household.domain.usecase.ToggleSecretModeUseCase
import com.homelab.household.domain.usecase.UndoChangeAnswerUseCase
import com.homelab.household.domain.usecase.UndoHeldFactAnswerUseCase
import com.homelab.household.domain.usecase.UnlockSecretChatsUseCase
import com.homelab.household.domain.usecase.UpdateAgentUseCase
import com.homelab.household.domain.usecase.UpdateSpaceSettingsUseCase
import com.homelab.household.domain.usecase.WithdrawChangeUseCase
import com.homelab.household.domain.usecase.impl.AnswerChangeUseCaseImpl
import com.homelab.household.domain.usecase.impl.AnswerHeldFactUseCaseImpl
import com.homelab.household.domain.usecase.impl.ApprovePinResetUseCaseImpl
import com.homelab.household.domain.usecase.impl.ArchiveSessionUseCaseImpl
import com.homelab.household.domain.usecase.impl.AsksBeforeSecretOffUseCaseImpl
import com.homelab.household.domain.usecase.impl.ChangePinUseCaseImpl
import com.homelab.household.domain.usecase.impl.CheckAuthStatusUseCaseImpl
import com.homelab.household.domain.usecase.impl.CheckServerHealthUseCaseImpl
import com.homelab.household.domain.usecase.impl.ConnectCalendarUseCaseImpl
import com.homelab.household.domain.usecase.impl.CreateAgentUseCaseImpl
import com.homelab.household.domain.usecase.impl.CreateInviteUseCaseImpl
import com.homelab.household.domain.usecase.impl.CreateSessionUseCaseImpl
import com.homelab.household.domain.usecase.impl.DecideToolProposalUseCaseImpl
import com.homelab.household.domain.usecase.impl.DeclineSecretOfferUseCaseImpl
import com.homelab.household.domain.usecase.impl.DeleteAgentUseCaseImpl
import com.homelab.household.domain.usecase.impl.DeleteSessionUseCaseImpl
import com.homelab.household.domain.usecase.impl.FirstRunOnboardUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetAgentUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetCalendarSourcesUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetCalendarUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetChangesToCheckUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetCurrentUserUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetHouseholdSpaceUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetHouseholdWeekUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetHubHostUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetLocalNetworkStatusUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetLookedOverUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetMemoryPageUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetPersonalSpaceUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetSessionUseCaseImpl
import com.homelab.household.domain.usecase.impl.GetToolApprovalsUseCaseImpl
import com.homelab.household.domain.usecase.impl.HasStoredSessionUseCaseImpl
import com.homelab.household.domain.usecase.impl.JoinHouseholdUseCaseImpl
import com.homelab.household.domain.usecase.impl.LeaveHouseholdUseCaseImpl
import com.homelab.household.domain.usecase.impl.ListAgentsUseCaseImpl
import com.homelab.household.domain.usecase.impl.ListHouseholdMembersUseCaseImpl
import com.homelab.household.domain.usecase.impl.ListMembersUseCaseImpl
import com.homelab.household.domain.usecase.impl.ListSessionsUseCaseImpl
import com.homelab.household.domain.usecase.impl.LoginUseCaseImpl
import com.homelab.household.domain.usecase.impl.LogoutUseCaseImpl
import com.homelab.household.domain.usecase.impl.LookUpInviteUseCaseImpl
import com.homelab.household.domain.usecase.impl.ObserveHubUnreachableUseCaseImpl
import com.homelab.household.domain.usecase.impl.ObserveMessagesUseCaseImpl
import com.homelab.household.domain.usecase.impl.ObserveServerStatusUseCaseImpl
import com.homelab.household.domain.usecase.impl.ObserveSignedOutUseCaseImpl
import com.homelab.household.domain.usecase.impl.PickCalendarsUseCaseImpl
import com.homelab.household.domain.usecase.impl.RedeemPinResetUseCaseImpl
import com.homelab.household.domain.usecase.impl.RegenerateAnswerUseCaseImpl
import com.homelab.household.domain.usecase.impl.RemoveCalendarUseCaseImpl
import com.homelab.household.domain.usecase.impl.RemoveMemberUseCaseImpl
import com.homelab.household.domain.usecase.impl.RemoveMemoryUseCaseImpl
import com.homelab.household.domain.usecase.impl.RenewSessionUseCaseImpl
import com.homelab.household.domain.usecase.impl.RestoreAgentUseCaseImpl
import com.homelab.household.domain.usecase.impl.RestoreChangeUseCaseImpl
import com.homelab.household.domain.usecase.impl.RestoreMemoryUseCaseImpl
import com.homelab.household.domain.usecase.impl.ResumeTurnUseCaseImpl
import com.homelab.household.domain.usecase.impl.RetryMessageUseCaseImpl
import com.homelab.household.domain.usecase.impl.SetToolApprovalUseCaseImpl
import com.homelab.household.domain.usecase.impl.StartGoogleCalendarSignInUseCaseImpl
import com.homelab.household.domain.usecase.impl.StopAskingBeforeSecretOffUseCaseImpl
import com.homelab.household.domain.usecase.impl.StreamChatTurnUseCaseImpl
import com.homelab.household.domain.usecase.impl.ToggleSecretModeUseCaseImpl
import com.homelab.household.domain.usecase.impl.UndoChangeAnswerUseCaseImpl
import com.homelab.household.domain.usecase.impl.UndoHeldFactAnswerUseCaseImpl
import com.homelab.household.domain.usecase.impl.UnlockSecretChatsUseCaseImpl
import com.homelab.household.domain.usecase.impl.UpdateAgentUseCaseImpl
import com.homelab.household.domain.usecase.impl.UpdateSpaceSettingsUseCaseImpl
import com.homelab.household.domain.usecase.impl.WithdrawChangeUseCaseImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.module

val domainModule =
    module {
        // When secret chats lock again: idle, the app leaving the screen, signing out. One for the app,
        // on a scope of its own that lives as long as the app does.
        single {
            SecretLockController(
                unlocks = get(),
                signedOut = get<AuthRepository>().observeSignedOut(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
        }

        // Whether the app hides from the app switcher: while secret chats are unlocked, and until the
        // member is back after leaving. Read by both platform apps.
        single {
            AppSwitcherPrivacy(
                unlocked = get<SecretUnlockRepository>().holding,
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
        }

        // When the app explains local network access and when it says access is off (#5). One for
        // the app: "Not now" lasts as long as the process does.
        single {
            LocalNetworkGate(
                access = get(),
                choices = get(),
                hasStoredSession = get(),
                hubUnreachable = get<HubEventsRepository>().observeUnreachable(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
        }

        // Session use cases
        factory<CreateSessionUseCase> { CreateSessionUseCaseImpl(get()) }
        factory<GetSessionUseCase> { GetSessionUseCaseImpl(get()) }
        factory<ListSessionsUseCase> { ListSessionsUseCaseImpl(get()) }
        factory<ArchiveSessionUseCase> { ArchiveSessionUseCaseImpl(get()) }
        factory<DeclineSecretOfferUseCase> { DeclineSecretOfferUseCaseImpl(get()) }
        factory<ToggleSecretModeUseCase> { ToggleSecretModeUseCaseImpl(get()) }
        factory<DeleteSessionUseCase> { DeleteSessionUseCaseImpl(get()) }
        factory<DecideToolProposalUseCase> { DecideToolProposalUseCaseImpl(get()) }
        factory<ObserveMessagesUseCase> { ObserveMessagesUseCaseImpl(get()) }
        factory<RetryMessageUseCase> { RetryMessageUseCaseImpl(get()) }
        factory<StreamChatTurnUseCase> { StreamChatTurnUseCaseImpl(get()) }
        factory<RegenerateAnswerUseCase> { RegenerateAnswerUseCaseImpl(get()) }
        factory<ResumeTurnUseCase> { ResumeTurnUseCaseImpl(get()) }

        // Auth use cases
        factory<LoginUseCase> { LoginUseCaseImpl(get()) }
        factory<FirstRunOnboardUseCase> { FirstRunOnboardUseCaseImpl(get()) }
        factory<ListMembersUseCase> { ListMembersUseCaseImpl(get()) }
        factory<CheckAuthStatusUseCase> { CheckAuthStatusUseCaseImpl(get()) }
        factory<GetCurrentUserUseCase> { GetCurrentUserUseCaseImpl(get()) }
        factory<LogoutUseCase> { LogoutUseCaseImpl(get(), get()) }
        factory<UnlockSecretChatsUseCase> { UnlockSecretChatsUseCaseImpl(get()) }
        factory<AsksBeforeSecretOffUseCase> { AsksBeforeSecretOffUseCaseImpl(get(), get()) }
        factory<StopAskingBeforeSecretOffUseCase> { StopAskingBeforeSecretOffUseCaseImpl(get(), get()) }
        factory<GetHubHostUseCase> { GetHubHostUseCaseImpl(get()) }
        factory<HasStoredSessionUseCase> { HasStoredSessionUseCaseImpl(get()) }
        factory<ObserveSignedOutUseCase> { ObserveSignedOutUseCaseImpl(get()) }
        factory<RenewSessionUseCase> { RenewSessionUseCaseImpl(get()) }
        factory<LookUpInviteUseCase> { LookUpInviteUseCaseImpl(get()) }
        factory<JoinHouseholdUseCase> { JoinHouseholdUseCaseImpl(get()) }
        factory<RedeemPinResetUseCase> { RedeemPinResetUseCaseImpl(get()) }

        // Household member use cases
        factory<ListHouseholdMembersUseCase> { ListHouseholdMembersUseCaseImpl(get()) }
        factory<CreateInviteUseCase> { CreateInviteUseCaseImpl(get()) }
        factory<ApprovePinResetUseCase> { ApprovePinResetUseCaseImpl(get()) }
        factory<ChangePinUseCase> { ChangePinUseCaseImpl(get()) }
        factory<RemoveMemberUseCase> { RemoveMemberUseCaseImpl(get()) }
        factory<LeaveHouseholdUseCase> { LeaveHouseholdUseCaseImpl(get()) }

        // Server status use cases
        factory<ObserveServerStatusUseCase> { ObserveServerStatusUseCaseImpl(get()) }
        factory<ObserveHubUnreachableUseCase> { ObserveHubUnreachableUseCaseImpl(get()) }
        factory<GetLocalNetworkStatusUseCase> { GetLocalNetworkStatusUseCaseImpl(get()) }
        factory<CheckServerHealthUseCase> { CheckServerHealthUseCaseImpl(get()) }

        // Secret lock use cases

        // Memory use cases
        factory<GetMemoryPageUseCase> { GetMemoryPageUseCaseImpl(get()) }
        factory<RemoveMemoryUseCase> { RemoveMemoryUseCaseImpl(get()) }
        factory<RestoreMemoryUseCase> { RestoreMemoryUseCaseImpl(get()) }
        factory<WithdrawChangeUseCase> { WithdrawChangeUseCaseImpl(get()) }
        factory<RestoreChangeUseCase> { RestoreChangeUseCaseImpl(get()) }
        factory<GetChangesToCheckUseCase> { GetChangesToCheckUseCaseImpl(get()) }
        factory<AnswerChangeUseCase> { AnswerChangeUseCaseImpl(get()) }
        factory<UndoChangeAnswerUseCase> { UndoChangeAnswerUseCaseImpl(get()) }
        factory<AnswerHeldFactUseCase> { AnswerHeldFactUseCaseImpl(get()) }
        factory<UndoHeldFactAnswerUseCase> { UndoHeldFactAnswerUseCaseImpl(get()) }
        factory<GetLookedOverUseCase> { GetLookedOverUseCaseImpl(get()) }

        // Space & Agent use cases
        factory<GetPersonalSpaceUseCase> { GetPersonalSpaceUseCaseImpl(get()) }
        factory<GetHouseholdSpaceUseCase> { GetHouseholdSpaceUseCaseImpl(get()) }
        factory<UpdateSpaceSettingsUseCase> { UpdateSpaceSettingsUseCaseImpl(get()) }
        factory<ListAgentsUseCase> { ListAgentsUseCaseImpl(get()) }
        factory<GetAgentUseCase> { GetAgentUseCaseImpl(get()) }
        factory<CreateAgentUseCase> { CreateAgentUseCaseImpl(get()) }
        factory<UpdateAgentUseCase> { UpdateAgentUseCaseImpl(get()) }
        factory<DeleteAgentUseCase> { DeleteAgentUseCaseImpl(get()) }
        factory<RestoreAgentUseCase> { RestoreAgentUseCaseImpl(get()) }

        // Calendar connection use cases
        factory<GetCalendarUseCase> { GetCalendarUseCaseImpl(get()) }
        factory<ConnectCalendarUseCase> { ConnectCalendarUseCaseImpl(get()) }
        factory<RemoveCalendarUseCase> { RemoveCalendarUseCaseImpl(get()) }
        factory<GetCalendarSourcesUseCase> { GetCalendarSourcesUseCaseImpl(get()) }
        factory<PickCalendarsUseCase> { PickCalendarsUseCaseImpl(get()) }
        factory<StartGoogleCalendarSignInUseCase> { StartGoogleCalendarSignInUseCaseImpl(get()) }
        factory<GetHouseholdWeekUseCase> { GetHouseholdWeekUseCaseImpl(get(), get()) }

        // Which writes agents do without asking
        factory<GetToolApprovalsUseCase> { GetToolApprovalsUseCaseImpl(get()) }
        factory<SetToolApprovalUseCase> { SetToolApprovalUseCaseImpl(get()) }
    }
