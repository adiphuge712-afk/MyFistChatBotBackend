package MyFirstSpringAiModel.MyFirstSpringAiModel.policy;

import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;

/** A usage quota that applies to some kind of caller. New quota rules are new implementations. */
public interface UsageLimitPolicy {

	boolean supports(ChatIdentity identity);

	/** Throws if the caller has no prompts left. */
	void check(ChatIdentity identity);

	/** Called once a prompt is accepted, before the model is called, so failed calls still count. */
	void record(ChatIdentity identity);

	int remaining(ChatIdentity identity);
}
