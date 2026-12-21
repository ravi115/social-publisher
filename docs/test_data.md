# Test data

Every test and its status, so we always know what is done. Statuses: **Pass**, **Fail**, **Pending** (to write or run), **TBD** (needs a decision or something outside our control). Update this file whenever a test is added or its result changes. The cases are described in [test](test.md) and the [LLD](lld.md#unit-tests).

Last full run: 2026-12-21, on the image with MCP: unit, mock and database tests; the API suite on H2 with LocalStack, on PostgreSQL and on MySQL; the 10 replica cases on 3 replicas. Nothing failed.
Very large file: a 2.6 GB file through YouTube, LinkedIn and Instagram, 18 cases, 2026-12-20 (`BIG_FILE=… FEATURES=classpath:features/big`, see [test](test.md)). Instagram again with the 2.6 GB file and `INSTAGRAM_MAX_MB=4096`: 6 of 6 pass, the mock read all 2,612,603,800 bytes with the same SHA-256, one container, one post.

| Pass | Fail | Pending | TBD | Total |
|---|---|---|---|---|
| 437 | 0 | 1 | 1 | 439 |


## Mock platform self-tests (JUnit)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 1 | `ControlFeatureTest.[1:7] a fault, a call, the call log, and bytes received` |  | Pass |
| 2 | `MockPlatformTest.dropClosesTheConnectionAfterReadingTheRequest` |  | Pass |
| 3 | `MockPlatformTest.timeoutNeverAnswersUntilReset` |  | Pass |
| 4 | `MockPlatformTest.youtubeDropKeepsHalfThenResumes` |  | Pass |
| 5 | `MockPlatformTest.fileHostModes` |  | Pass |
| 6 | `MockPlatformTest.instagramListsMediaPageByPage` |  | Pass |
| 7 | `MockPlatformTest.linkedinVideoPartsEtagsFinalizeProcessingAndPost` |  | Pass |
| 8 | `MockPlatformTest.youtubeResumableUploadWithResumeAndCompletedAnswerRepeated` |  | Pass |
| 9 | `MockPlatformTest.youtubeCompleteThenHoldOnTheLastPieceMakesTheVideoOnce` |  | Pass |
| 10 | `MockPlatformTest.completeThenHoldDoesTheWorkThenWaitsForRelease` |  | Pass |
| 11 | `MockPlatformTest.aLargeUploadIsCountedAndHashed` |  | Pass |
| 12 | `MockPlatformTest.youtubeStartRefusesWhatWeMustRemove` |  | Pass |
| 13 | `MockPlatformTest.instagramHappyPathWithContainerProgressAndOnePublish` |  | Pass |
| 14 | `MockPlatformTest.youtubeProcessingFailedShowsReason` |  | Pass |
| 15 | `MockPlatformTest.instagramContainerErrorAndExpiredNeverPublish` |  | Pass |
| 16 | `MockPlatformTest.signInScenariosStillWork` |  | Pass |
| 17 | `MockPlatformTest.instagramCarouselAndValidation` |  | Pass |
| 18 | `MockPlatformTest.youtubeProcessingThumbnailListUpdateDelete` |  | Pass |
| 19 | `MockPlatformTest.resetClearsEverythingAndReleasesHolds` |  | Pass |
| 20 | `MockPlatformTest.slowAnswersAfterTheDelayWithTheWorkDone` |  | Pass |
| 21 | `MockPlatformTest.failFaultHitsTheNthCallOnlyAndTimesRepeats` |  | Pass |
| 22 | `MockPlatformTest.linkedinProcessingFailed` |  | Pass |
| 23 | `MockPlatformTest.linkedinImagePostGetChangeDelete` |  | Pass |

## API tests (Karate, real image, H2)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 24 | `[1.1:19] register youtube` |  | Pass |
| 25 | `[1.2:19] register LinkedIn` |  | Pass |
| 26 | `[1.3:19] register INSTAGRAM` |  | Pass |
| 27 | `[2:25] unknown platform` |  | Pass |
| 28 | `[3.1:45] YOUTUBE without client_id` |  | Pass |
| 29 | `[3.2:45] YOUTUBE without client_secret` |  | Pass |
| 30 | `[3.3:45] YOUTUBE without scope` |  | Pass |
| 31 | `[3.4:45] LINKEDIN without client_id` |  | Pass |
| 32 | `[3.5:45] LINKEDIN without client_secret` |  | Pass |
| 33 | `[3.6:45] LINKEDIN without scope` |  | Pass |
| 34 | `[3.7:45] INSTAGRAM without client_id` |  | Pass |
| 35 | `[3.8:45] INSTAGRAM without client_secret` |  | Pass |
| 36 | `[3.9:45] INSTAGRAM without config_id` |  | Pass |
| 37 | `[3.10:45] INSTAGRAM without api_version` |  | Pass |
| 38 | `[4.1:67] LinkedIn without the header Linkedin-Version` |  | Pass |
| 39 | `[4.2:67] LinkedIn without the header X-Restli-Protocol-Version` |  | Pass |
| 40 | `[5:72] life of a registration` |  | Pass |
| 41 | `[1.1:44] a video of 5000 bytes through a range host arrives whole, in pieces, as one video` |  | Pass |
| 42 | `[1.2:44] a video of 5242880 bytes through a range host arrives whole, in pieces, as one video` |  | Pass |
| 43 | `[1.3:44] a video of 5242880 bytes through a get-only host arrives whole, in pieces, as one video` |  | Pass |
| 44 | `[1.4:44] a video of 1572864 bytes through a no-range host arrives whole, in pieces, as one video` |  | Pass |
| 45 | `[2:51] a link that gives no size is refused, nothing is sent to YouTube` |  | Pass |
| 46 | `[3:69] the cover is set only after YouTube has processed the video` |  | Pass |
| 47 | `[4:92] YouTube refuses the video with a 4xx, the call is made once` |  | Pass |
| 48 | `[5:115] a connection dropped in the middle of the file is resumed from the byte YouTube has` |  | Pass |
| 49 | `[6:141] list, get, change and delete a video` |  | Pass |
| 50 | `[1.1:18] get api/platforms needs the right key` |  | Pass |
| 51 | `[1.2:18] post api/platforms needs the right key` |  | Pass |
| 52 | `[1.3:18] get api/platforms/supported needs the right key` |  | Pass |
| 53 | `[1.4:18] get api/platforms/youtube needs the right key` |  | Pass |
| 54 | `[1.5:18] put api/platforms/youtube needs the right key` |  | Pass |
| 55 | `[1.6:18] delete api/platforms/youtube needs the right key` |  | Pass |
| 56 | `[1.7:18] put api/platforms/youtube/status needs the right key` |  | Pass |
| 57 | `[1.8:18] post api/platforms/youtube/connect needs the right key` |  | Pass |
| 58 | `[1.9:18] get api/accounts needs the right key` |  | Pass |
| 59 | `[1.10:18] get api/accounts/00000000-0000-0000-0000-000000000000 needs the right key` |  | Pass |
| 60 | `[1.11:18] delete api/accounts/00000000-0000-0000-0000-000000000000 needs the right key` |  | Pass |
| 61 | `[2.1:37] swagger-ui/index.html is open` |  | Pass |
| 62 | `[2.2:37] social-publisher.yaml is open` |  | Pass |
| 63 | `[2.3:37] actuator/health is open` |  | Pass |
| 64 | `[1:8] an image` |  | Pass |
| 65 | `[2:24] a story with a video` |  | Pass |
| 66 | `[3:39] a carousel creates one container per item, then the parent, then publishes once` |  | Pass |
| 67 | `[4:64] list posts page by page, and get one` |  | Pass |
| 68 | `[1:8] one call to Instagram with the account's token, no upload row` |  | Pass |
| 69 | `[1:8] a reel is posted once, with the caller's fields unchanged` |  | Pass |
| 70 | `[2:38] the container is still processing for a while, publish is called once` |  | Pass |
| 71 | `[3:60] the container ends in ERROR, publish is never called` |  | Pass |
| 72 | `[4.1:90] a bad request is refused with 400 and the field named` |  | Pass |
| 73 | `[4.2:90] a bad request is refused with 400 and the field named` |  | Pass |
| 74 | `[4.3:90] a bad request is refused with 400 and the field named` |  | Pass |
| 75 | `[4.4:90] a bad request is refused with 400 and the field named` |  | Pass |
| 76 | `[5:97] an unknown account and another upload's id are 404` |  | Pass |
| 77 | `[1.1:48] connect YOUTUBE` |  | Pass |
| 78 | `[1.2:48] connect LINKEDIN` |  | Pass |
| 79 | `[1.3:48] connect INSTAGRAM` |  | Pass |
| 80 | `[2:54] one Instagram sign-in with two accounts` |  | Pass |
| 81 | `[3.1:74] YOUTUBE sign-in with code noperm ends in permissions` |  | Pass |
| 82 | `[3.2:74] LINKEDIN sign-in with code noperm ends in permissions` |  | Pass |
| 83 | `[3.3:74] INSTAGRAM sign-in with code noperm ends in permissions` |  | Pass |
| 84 | `[3.4:74] YOUTUBE sign-in with code bad ends in platform` |  | Pass |
| 85 | `[3.5:74] LINKEDIN sign-in with code bad ends in platform` |  | Pass |
| 86 | `[3.6:74] INSTAGRAM sign-in with code bad ends in platform` |  | Pass |
| 87 | `[3.7:74] INSTAGRAM sign-in with code none ends in platform` |  | Pass |
| 88 | `[4:84] cancelled, expired and reused sign-ins` |  | Pass |
| 89 | `[5:120] unregistered and disabled platforms` |  | Pass |
| 90 | `[6:147] a token past its expiry without a refresh token` |  | Pass |
| 91 | `[1:3] an account of another platform is 400, and nothing is saved` |  | Pass |
| 92 | `[2:17] an account that is not CONNECTED is 409` |  | Pass |
| 93 | `[3:41] a disabled platform is 503 with its message` |  | Pass |
| 94 | `[1:9] a huge JSON error from the platform is cut to at most 2,000 characters` |  | Pass |
| 95 | `[2:23] an HTML page from a proxy is stored as a short JSON error` |  | Pass |
| 96 | `[3:43] request, upload_uri and file links are in no response and no log line` |  | Pass |
| 97 | `[1:16] a 5xx twice, then success: retried after the delay, the post is made once` |  | Pass |
| 98 | `[2:35] the platform never answers a step, it is retried and succeeds, the post is made once` |  | Pass |
| 99 | `[3:47] a 5xx on every try is FAILED after the sixth failure` |  | Pass |
| 100 | `[4.1:63] a 4xx on the create_container step is FAILED at once, the call is made once` |  | Pass |
| 101 | `[4.2:63] a 4xx on the container_status step is FAILED at once, the call is made once` |  | Pass |
| 102 | `[4.3:63] a 4xx on the media_publish step is FAILED at once, the call is made once` |  | Pass |
| 103 | `[5:69] a first attempt on a dropped connection is not retried by the client, the worker retries it later` |  | Pass |
| 104 | `[6:79] the mock closes the connection after answering, the next call is made on a new one` |  | Pass |
| 105 | `[1:15] disconnect is 409 while an upload runs, then 204 and the uploads are gone` |  | Pass |
| 106 | `[2:52] the same request sent twice is two uploads and two posts` |  | Pass |
| 107 | `[1:8] the host pauses between chunks, the whole file arrives and the SHA-256 matches` |  | Pass |
| 108 | `[1:9] filters, paging and the newest first` |  | Pass |
| 109 | `[2:89] a size over 200 is refused` |  | Pass |
| 110 | `[1:18] a text post carries author and lifecycleState, nothing else added` |  | Pass |
| 111 | `[2:28] one image goes in content.media, no link field is sent on` |  | Pass |
| 112 | `[3:37] several images go in content.multiImage in order` |  | Pass |
| 113 | `[4:47] a document` |  | Pass |
| 114 | `[5:54] a video in parts, with a cover and captions, waits for AVAILABLE, one post, file intact` |  | Pass |
| 115 | `[6:81] a video that LinkedIn cannot process is FAILED and nothing is posted` |  | Pass |
| 116 | `[7:96] an article, a poll and a reshare` |  | Pass |
| 117 | `[8:107] the publish call times out or fails with 5xx: never repeated, the upload says it was interrupted` |  | Pass |
| 118 | `[9:124] LinkedIn refuses the post with a 4xx: FAILED with its error` |  | Pass |
| 119 | `[10.1:142] a bad request is refused with 400 and the field named` |  | Pass |
| 120 | `[10.2:142] a bad request is refused with 400 and the field named` |  | Pass |
| 121 | `[10.3:142] a bad request is refused with 400 and the field named` |  | Pass |
| 122 | `[10.4:142] a bad request is refused with 400 and the field named` |  | Pass |
| 123 | `[10.5:142] a bad request is refused with 400 and the field named` |  | Pass |
| 124 | `[10.6:142] a bad request is refused with 400 and the field named` |  | Pass |
| 125 | `[10.7:142] a bad request is refused with 400 and the field named` |  | Pass |
| 126 | `[11:152] change and delete a post` |  | Pass |

## Unit tests, module api

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 127 | `DomainTest.accountExpiresOnlyWhenItCannotBeRenewed` |  | Pass |
| 128 | `DomainTest.platformNamesIgnoreCaseAndUnknownOnesAreRejected` |  | Pass |
| 129 | `UploadErrorTest.storedJsonStaysWithinTheLimitWhenTextsNeedEscaping` |  | Pass |
| 130 | `UploadErrorTest.youTubeReasonIsTakenFromTheFirstEntryOfErrorsAndCut` |  | Pass |
| 131 | `UploadErrorTest.noStackTraceOrExceptionTextAppearsInAnyDetailOrInTheStoredJson` |  | Pass |
| 132 | `UploadErrorTest.platformAnswerWithAnErrorStatusHasSourcePlatformAndKeepsItsStatus` |  | Pass |
| 133 | `UploadErrorTest.emptyStoredTextReadsBackAsNoError` |  | Pass |
| 134 | `UploadErrorTest.detailIsCutAtFiveHundredCharacters` |  | Pass |
| 135 | `UploadErrorTest.storedJsonIsValidAndAtMostTwoThousandCharactersEvenForAHugeReply` |  | Pass |
| 136 | `UploadErrorTest.errorReadsBackFromItsStoredJson` |  | Pass |
| 137 | `UploadErrorTest.platformCallMarkedAsNetworkHasSourceNetwork` |  | Pass |
| 138 | `UploadErrorTest.timeoutAndIoFailuresAnywhereInTheCauseChainHaveSourceNetwork` |  | Pass |
| 139 | `UploadErrorTest.unknownPlatformFieldsAreDropped` |  | Pass |
| 140 | `UploadErrorTest.anyOtherFailureHasSourceServiceWithAFixedDetail` |  | Pass |
| 141 | `UploadErrorTest.everyPlatformTextIsCutAtThreeHundredCharacters` |  | Pass |
| 142 | `UploadErrorTest.platformFailureDetailUsesThePlatformsOwnMessageNotTheExceptionMessage` |  | Pass |
| 143 | `UploadErrorTest.replyThatIsNotAJsonObjectGivesNoPlatformFields` |  | Pass |
| 144 | `UploadErrorTest.storedJsonStaysWithinTheLimitWhenOnlyTheDetailIsHuge` |  | Pass |

## Unit tests, module root

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 145 | `ApplicationStartsTest.appConfigIsEncryptedInTheTableAndReadsBack` |  | Pass |
| 146 | `LogMaskingTest.jsonTokenFieldsInAMessageAreMasked` |  | Pass |
| 147 | `LogMaskingTest.loginCodeAndStateInAMessageAreMasked` |  | Pass |
| 148 | `LogMaskingTest.clientSecretInAMessageIsMasked` |  | Pass |
| 149 | `LogMaskingTest.accessTokenInAMessageIsMasked` |  | Pass |
| 150 | `LogMaskingTest.refreshTokenInAMessageIsMasked` |  | Pass |
| 151 | `LogMaskingTest.inputTokenAndSignedLinkSecretsAreMasked` |  | Pass |
| 152 | `LogMaskingTest.everyLineStartsWithATimestampAndEndsWithANewline` |  | Pass |
| 153 | `LogMaskingTest.maskingIsNotCaseSensitive` |  | Pass |
| 154 | `LogMaskingTest.bearerTokenInAMessageIsMasked` |  | Pass |
| 155 | `LogMaskingTest.secretsInAnExceptionMessageAndStackTraceAreMasked` |  | Pass |
| 156 | `LogMaskingTest.ordinaryTextIsLeftAsItIs` |  | Pass |

## Unit tests, module impl

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 157 | `AccountRepositoryTest.accountReturnedToCallersCarriesNoTokenText` |  | Pass |
| 158 | `AccountRepositoryTest.anotherExternalAccountOnTheSamePlatformIsAnotherRow` |  | Pass |
| 159 | `AccountRepositoryTest.theSameAccountSignedInAgainUpdatesOneRow` |  | Pass |
| 160 | `AccountRepositoryTest.refreshTokenIsKeptWhenThePlatformSendsNoNewOne` |  | Pass |
| 161 | `AccountRepositoryTest.updatedTokensAreEncryptedAndReplaceTheOldOnes` |  | Pass |
| 162 | `AccountRepositoryTest.tokensAreEncryptedInTheTableAndReadBackInClearText` |  | Pass |
| 163 | `PlatformClientFactoryTest.typedAccessorsReturnTheSameKeptClient` |  | Pass |
| 164 | `PlatformClientFactoryTest.eachRegistrationGetsItsOwnClientOfTheRightKind` |  | Pass |
| 165 | `PlatformClientFactoryTest.clientIsRebuiltAfterUpdatedAtChanges` |  | Pass |
| 166 | `PlatformClientFactoryTest.clientIsKeptWhileTheRegistrationIsUnchanged` |  | Pass |
| 167 | `PlatformClientTest.platformErrorBecomesPlatformCallException` |  | Pass |
| 168 | `PlatformClientTest.authorizationUrlIsEncoded` |  | Pass |
| 169 | `PlatformClientTest.linkedInTokenAndAccount` |  | Pass |
| 170 | `PlatformClientTest.instagramListsTheAssignedAccountsAndReadsJsonSentAsTextJavascript` |  | Pass |
| 171 | `HttpClientConfigTest.aConnectionTheServerClosedWhileIdleIsReplacedBeforeUse` |  | Pass |
| 172 | `HttpClientConfigTest.timeoutsAreTheConfiguredOnes` |  | Pass |
| 173 | `HttpClientConfigTest.poolSizesDefaultToTwoHundredAndOneHundred` |  | Pass |
| 174 | `HttpClientConfigTest.poolSizesAreTheConfiguredOnes` |  | Pass |
| 175 | `HttpClientConfigTest.automaticRetriesAreOffSoARequestIsSentOnlyOnce` |  | Pass |
| 176 | `TokenCipherTest.roundTripsAndUsesAFreshIv` |  | Pass |
| 177 | `TokenCipherTest.rejectsTamperedText` |  | Pass |
| 178 | `FileSourceTest.openFollowsRedirectsToo` |  | Pass |
| 179 | `FileSourceTest.hostServerErrorIsRetryable` |  | Pass |
| 180 | `FileSourceTest.addressThatIsNotHttpIsRejectedBeforeAnyRequest` |  | Pass |
| 181 | `FileSourceTest.linkThatRefusesHeadWorksBecauseOnlyGetIsUsed` |  | Pass |
| 182 | `FileSourceTest.closingAPieceReadFromAHostThatIgnoresRangeDoesNotDrainTheRestOfTheFile` |  | Pass |
| 183 | `FileSourceTest.contentTypeIsReadAndDefaultsToOctetStream` |  | Pass |
| 184 | `FileSourceTest.openAtTheStartOfAHostThatIgnoresRangeNeedsNoSkip` |  | Pass |
| 185 | `FileSourceTest.sizeProbeNeverReadsTheBodyOfAHostThatIgnoresRange` |  | Pass |
| 186 | `FileSourceTest.sixthRedirectIsRefused` |  | Pass |
| 187 | `FileSourceTest.sizeComesFromTheTotalOfAOneByteRangeRequest` |  | Pass |
| 188 | `FileSourceTest.redirectWithoutALocationIsRefused` |  | Pass |
| 189 | `FileSourceTest.hostThatAnswers200ToARangeIsReadFromTheStartAndSkippedAndCutAtTheLastByte` |  | Pass |
| 190 | `FileSourceTest.openReportsAMissingFile` |  | Pass |
| 191 | `FileSourceTest.sizeComesFromContentLengthWhenTheHostIgnoresRange` |  | Pass |
| 192 | `FileSourceTest.redirectsAreFollowedUpToFive` |  | Pass |
| 193 | `FileSourceTest.notFoundIsAnErrorTheCallerCanActOn` |  | Pass |
| 194 | `FileSourceTest.unreachableHostIsANetworkFailureAndTheMessageKeepsTheQueryOut` |  | Pass |
| 195 | `FileSourceTest.openReadsExactlyTheRequestedByteRange` |  | Pass |
| 196 | `FileSourceTest.linkWithoutASizeIsRejected` |  | Pass |
| 197 | `FileSourceTest.partialAnswerWithoutATotalIsRejected` |  | Pass |
| 198 | `InstagramPostServiceImplTest.getCallsInstagramWithThePostIdAndTheAccountsToken` |  | Pass |
| 199 | `InstagramPostServiceImplTest.postServiceHasNoWayToCreateAnUploadRow` |  | Pass |
| 200 | `InstagramPostServiceImplTest.listCallsInstagramForTheAccountsOwnUserIdWithItsToken` |  | Pass |
| 201 | `InstagramRequestValidatorTest.imageNeedsAnImageUrl` |  | Pass |
| 202 | `InstagramRequestValidatorTest.carouselItemNeedsExactlyOneOfImageOrVideoAndNamesTheItem` |  | Pass |
| 203 | `InstagramRequestValidatorTest.reelCoverMustBeHttpsWhenGiven` |  | Pass |
| 204 | `InstagramRequestValidatorTest.carouselWithOneItemIsRejected` |  | Pass |
| 205 | `InstagramRequestValidatorTest.storyWithNeitherImageNorVideoIsRejected` |  | Pass |
| 206 | `InstagramRequestValidatorTest.reelNeedsAVideoUrl` |  | Pass |
| 207 | `InstagramRequestValidatorTest.storyWithOneOfImageOrVideoIsAccepted` |  | Pass |
| 208 | `InstagramRequestValidatorTest.validatorBelongsToInstagram` |  | Pass |
| 209 | `InstagramRequestValidatorTest.carouselWithTwoAndWithTwentyItemsIsAccepted` |  | Pass |
| 210 | `InstagramRequestValidatorTest.carouselWithTwentyOneItemsIsRejected` |  | Pass |
| 211 | `InstagramRequestValidatorTest.storyWithBothImageAndVideoIsRejected` |  | Pass |
| 212 | `InstagramRequestValidatorTest.postTypesInstagramDoesNotOfferAreRejected` |  | Pass |
| 213 | `InstagramUploaderTest.resultGivesTheMediaIdAndPermalinkFromTheRow` |  | Pass |
| 214 | `InstagramUploaderTest.carouselCreatesOneItemContainerPerStepAndKeepsTheOnesAlreadyMade` |  | Pass |
| 215 | `InstagramUploaderTest.reelAndStoryOnlyAddTheirMediaType` |  | Pass |
| 216 | `InstagramUploaderTest.publishingAfterACrashWithTheMediaIdSavedOnlyReadsThePermalink` |  | Pass |
| 217 | `InstagramUploaderTest.publishingPublishesAFinishedContainerOnceAndSavesTheMediaIdBeforeReadingThePermalink` |  | Pass |
| 218 | `InstagramUploaderTest.containerThatIsNotReadyAtPublishingFailsInsteadOfPublishing` |  | Pass |
| 219 | `InstagramUploaderTest.containerInErrorFailsAtOnceWithInstagramsReasonAndIsNotRetryable` |  | Pass |
| 220 | `InstagramUploaderTest.acceptedRowThatAlreadyHasAContainerMovesOnWithoutCreatingAnother` |  | Pass |
| 221 | `InstagramUploaderTest.carouselMakesTheNextItemRightAwayWhileItemsAreMissing` |  | Pass |
| 222 | `InstagramUploaderTest.containerInProgressIsCheckedAgainLater` |  | Pass |
| 223 | `InstagramUploaderTest.imageContainerIsCreatedWithTheCallersFieldsUnchangedAndSaved` |  | Pass |
| 224 | `InstagramUploaderTest.finishedUploadsAreLeftAlone` |  | Pass |
| 225 | `InstagramUploaderTest.clientErrorFromInstagramPropagatesAsNotRetryable` |  | Pass |
| 226 | `InstagramUploaderTest.finishedContainerMovesToPublishing` |  | Pass |
| 227 | `InstagramUploaderTest.permalinkIsOptionalWhenInstagramDoesNotReturnOne` |  | Pass |
| 228 | `InstagramUploaderTest.serverErrorFromInstagramPropagatesAsRetryableAndSavesNothing` |  | Pass |
| 229 | `InstagramUploaderTest.containerAlreadyPublishedAfterACrashEndsPublishedWithNoPostIdAndIsNotPublishedAgain` |  | Pass |
| 230 | `InstagramUploaderTest.carouselParentIsCreatedOnlyWhenEveryItemIsFinished` |  | Pass |
| 231 | `LinkedInPostServiceImplTest.changeWithNoChangeableFieldIsRejectedWithoutCallingLinkedIn` |  | Pass |
| 232 | `LinkedInPostServiceImplTest.changeSendsOnlyTheChangeableFieldsWithTheUrnFromThePathAndTheAccountsToken` |  | Pass |
| 233 | `LinkedInPostServiceImplTest.postServiceHasNoWayToCreateAnUploadRow` |  | Pass |
| 234 | `LinkedInPostServiceImplTest.getCallsLinkedInWithThePostUrnAndTheAccountsToken` |  | Pass |
| 235 | `LinkedInPostServiceImplTest.deleteCallsLinkedInWithThePostUrnAndTheAccountsToken` |  | Pass |
| 236 | `LinkedInRequestValidatorTest.pollNeedsAPollObject` |  | Pass |
| 237 | `LinkedInRequestValidatorTest.validatorBelongsToLinkedIn` |  | Pass |
| 238 | `LinkedInRequestValidatorTest.reshareNeedsAParent` |  | Pass |
| 239 | `LinkedInRequestValidatorTest.videoNeedsAnHttpsVideoUrlAndAnyOptionalFileLinkMustBeHttpsToo` |  | Pass |
| 240 | `LinkedInRequestValidatorTest.postTypesLinkedInDoesNotOfferAreRejected` |  | Pass |
| 241 | `LinkedInRequestValidatorTest.documentNeedsAnHttpsDocumentUrlAndATitle` |  | Pass |
| 242 | `LinkedInRequestValidatorTest.textNeedsCommentary` |  | Pass |
| 243 | `LinkedInRequestValidatorTest.everyImageNeedsAnHttpsLink` |  | Pass |
| 244 | `LinkedInRequestValidatorTest.imageNeedsOneToTwentyImages` |  | Pass |
| 245 | `LinkedInRequestValidatorTest.articleNeedsASourceAndAnyThumbnailMustBeHttps` |  | Pass |
| 246 | `LinkedInUploaderTest.restartAfterACrashAsksOnlyForTheAddressesThatAreMissing` |  | Pass |
| 247 | `LinkedInUploaderTest.everyPartsETagIsSavedAndPartsGoToTheirOwnAddresses` |  | Pass |
| 248 | `LinkedInUploaderTest.videoLinkedInCouldNotProcessFailsTheUpload` |  | Pass |
| 249 | `LinkedInUploaderTest.imagesAreListedAndEachGetsAnAddressSavedBeforeMovingOn` |  | Pass |
| 250 | `LinkedInUploaderTest.afterTheLastImageTheStepMovesToPublishing` |  | Pass |
| 251 | `LinkedInUploaderTest.serverErrorOnThePostCallIsAlsoNotRepeated` |  | Pass |
| 252 | `LinkedInUploaderTest.videoPostFlowMakesEachCallOnceAndPostsOnce` |  | Pass |
| 253 | `LinkedInUploaderTest.videoCoverAndCaptionsAreAskedForWhenTheRequestHasThem` |  | Pass |
| 254 | `LinkedInUploaderTest.timeoutOrServerErrorOnThePostCallIsNotRepeatedAndEndsWithTheInterruptedMessage` |  | Pass |
| 255 | `LinkedInUploaderTest.videoWaitsUntilLinkedInSaysAvailable` |  | Pass |
| 256 | `LinkedInUploaderTest.videoIsFinishedWithTheETagsInPartOrderOnceEveryPartIsSent` |  | Pass |
| 257 | `LinkedInUploaderTest.rowFoundInPostingWithoutAPostIdEndsFailedWithTheInterruptedMessageAndSendsNothing` |  | Pass |
| 258 | `LinkedInUploaderTest.restartSendsOnlyThePartsThatHaveNoETagYet` |  | Pass |
| 259 | `LinkedInUploaderTest.rowThatAlreadyHasAPostIdEndsPublishedWithoutCallingLinkedIn` |  | Pass |
| 260 | `LinkedInUploaderTest.imageIsSentWholeToItsAddressInOneRequest` |  | Pass |
| 261 | `LinkedInUploaderTest.videoSizeComesFromTheFileAndItsPartsAreSaved` |  | Pass |
| 262 | `LinkedInUploaderTest.textPostNeedsNoFilesAndGoesStraightToPublishing` |  | Pass |
| 263 | `LinkedInUploaderTest.postBodyHasTheAuthorTheFileIdsAndNoFileLinks` |  | Pass |
| 264 | `LinkedInUploaderTest.finishedUploadsAreLeftAlone` |  | Pass |
| 265 | `LinkedInUploaderTest.clientErrorOnThePostCallIsReportedAsLinkedInsOwnError` |  | Pass |
| 266 | `LinkedInUploaderTest.postIsMarkedPostingBeforeTheCallGoesOutAndIsSavedWithItsLinkAfter` |  | Pass |
| 267 | `DefinitionsTest.instagramNeedsConfigIdAndApiVersionAndCannotChangeOrDelete` |  | Pass |
| 268 | `DefinitionsTest.linkedInNeedsItsTwoVersionHeadersAndOffersSevenPostTypesWithoutList` |  | Pass |
| 269 | `DefinitionsTest.everyDefinitionKeepsTheClientSecretOutOfThePublicKeysByNamingIt` |  | Pass |
| 270 | `DefinitionsTest.everySupportedPlatformHasExactlyOneDefinition` |  | Pass |
| 271 | `DefinitionsTest.youTubeNeedsClientIdSecretAndScopeAndOffersVideoWithEveryOperation` |  | Pass |
| 272 | `PlatformRepositoryTest.callbackAddressComesFromTheConfiguredBase` |  | Pass |
| 273 | `PlatformRepositoryTest.appConfigIsEncryptedInTheTable` |  | Pass |
| 274 | `PlatformRepositoryTest.sameConfigEncryptsToDifferentTextEachTime` |  | Pass |
| 275 | `PlatformRepositoryTest.appConfigReadsBackTheSame` |  | Pass |
| 276 | `PlatformRepositoryTest.savingChangesUpdatesTheSameRowAndKeepsItEncrypted` |  | Pass |
| 277 | `PlatformServiceImplTest.duplicateIsRejected` |  | Pass |
| 278 | `PlatformServiceImplTest.secretIsNeverReturned` |  | Pass |
| 279 | `PlatformServiceImplTest.missingKeyIsRejected` |  | Pass |
| 280 | `PlatformServiceImplTest.enableClearsTheMessageAndDisableSetsADefault` |  | Pass |
| 281 | `PlatformServiceImplTest.deleteIsRefusedWhileAccountsExist` |  | Pass |
| 282 | `SignInServiceImplTest.refusesWithoutSavingAnything` |  | Pass |
| 283 | `SignInServiceImplTest.connects` |  | Pass |
| 284 | `PlatformUploadRepositoriesTest.savingTwiceUpdatesTheSameRow` |  | Pass |
| 285 | `PlatformUploadRepositoriesTest.deletingTheUploadDeletesItsPlatformRow` |  | Pass |
| 286 | `PlatformUploadRepositoriesTest.linkedInRepositorySavesAndReadsOnlyItsOwnTable` |  | Pass |
| 287 | `PlatformUploadRepositoriesTest.deletingAnAccountsUploadsDeletesTheirPlatformRows` |  | Pass |
| 288 | `PlatformUploadRepositoriesTest.instagramRepositorySavesAndReadsOnlyItsOwnTable` |  | Pass |
| 289 | `PlatformUploadRepositoriesTest.youTubeRepositorySavesAndReadsOnlyItsOwnTable` |  | Pass |
| 290 | `PlatformUploadRepositoriesTest.aRowUnderAnotherAccountIsNotFound` |  | Pass |
| 291 | `PlatformUploadRepositoriesTest.aPlatformRepositoryNeverReturnsAnotherPlatformsRow` |  | Pass |
| 292 | `RequestFieldsTest.requireTextNamesTheMissingField` |  | Pass |
| 293 | `RequestFieldsTest.addressRejectsOtherSchemesMissingHostAndInvalidText` |  | Pass |
| 294 | `RequestFieldsTest.linkRejectsPlainHttpWhenHttpsIsRequired` |  | Pass |
| 295 | `RequestFieldsTest.exactlyOneAcceptsOneAndChecksItIsHttps` |  | Pass |
| 296 | `RequestFieldsTest.exactlyOneRejectsNeitherAndBoth` |  | Pass |
| 297 | `RequestFieldsTest.addressAcceptsHttpAndHttpsWithAHost` |  | Pass |
| 298 | `RequestFieldsTest.linkRejectsOtherSchemesNoHostAndNonStringValues` |  | Pass |
| 299 | `RequestFieldsTest.linkAcceptsPlainHttpWhenHttpsIsNotRequired` |  | Pass |
| 300 | `RequestFieldsTest.linkAcceptsHttpsAndAbsentField` |  | Pass |
| 301 | `RequestFieldsTest.textReturnsNonBlankStringAndNullForMissingBlankOrNonString` |  | Pass |
| 302 | `RequestFieldsTest.requireLinkNeedsThePresenceAndAnHttpsValue` |  | Pass |
| 303 | `RetryPolicyTest.sixthFailureIsFinalSoThereIsNoDelay` |  | Pass |
| 304 | `RetryPolicyTest.delaysAreTenThirtyNinetySecondsThenFourAndAHalfThenThirteenAndAHalfMinutes` |  | Pass |
| 305 | `RetryPolicyTest.zeroOrNegativeFailureCountGivesNoDelay` |  | Pass |
| 306 | `UploadContextsTest.unregisteredPlatformIsNotFound` |  | Pass |
| 307 | `UploadContextsTest.lapsingTokenWithoutRefreshTokenAsksToReconnect` |  | Pass |
| 308 | `UploadContextsTest.tokenWithNoExpiryIsNeverRenewed` |  | Pass |
| 309 | `UploadContextsTest.accountWithoutStoredTokensIsNotFound` |  | Pass |
| 310 | `UploadContextsTest.tokenExpiringWithinTwoMinutesIsRenewedAndSaved` |  | Pass |
| 311 | `UploadContextsTest.unknownAccountIsNotFound` |  | Pass |
| 312 | `UploadContextsTest.tokenThatLastsBeyondTwoMinutesIsUsedAsIs` |  | Pass |
| 313 | `UploadContextsTest.alreadyExpiredTokenWithRefreshTokenIsRenewedAndSaved` |  | Pass |
| 314 | `UploadRepositoryImplTest.atMostOneUploadPerAccountIsClaimedAtATime` |  | Pass |
| 315 | `UploadRepositoryImplTest.finishingAStepReleasesTheClaimAndSchedulesTheNextRun` |  | Pass |
| 316 | `UploadRepositoryImplTest.theSameIdUnderAnotherAccountIsNotFound` |  | Pass |
| 317 | `UploadRepositoryImplTest.oneClaimantWinsARaceBetweenTwoThreads` |  | Pass |
| 318 | `UploadRepositoryImplTest.listingReturnsOnlyTheAccountsOwnUploads` |  | Pass |
| 319 | `UploadRepositoryImplTest.finishedUploadsAreNeverClaimed` |  | Pass |
| 320 | `UploadRepositoryImplTest.aClaimedRowIsSkippedUntilTheLeaseEnds` |  | Pass |
| 321 | `UploadRepositoryImplTest.deletingAnAccountRemovesOnlyItsUploads` |  | Pass |
| 322 | `UploadRepositoryImplTest.theSameIdUnderTwoAccountsAreTwoSeparateRows` |  | Pass |
| 323 | `UploadRepositoryImplTest.noRepositoryMethodReadsOrChangesARowWithoutAnAccount` |  | Pass |
| 324 | `UploadServiceImplTest.getOfAnUploadUnderAnotherAccountIsNotFound` |  | Pass |
| 325 | `UploadServiceImplTest.invalidRequestFromTheValidatorIsNotSaved` |  | Pass |
| 326 | `UploadServiceImplTest.bodyThatIsNotAJsonObjectIsRejected` |  | Pass |
| 327 | `UploadServiceImplTest.disabledPlatformIsUnavailableAndNothingIsSaved` |  | Pass |
| 328 | `UploadServiceImplTest.accountOfAnotherPlatformIsABadRequestAndNothingIsSaved` |  | Pass |
| 329 | `UploadServiceImplTest.platformThatIsNotRegisteredIsUnavailable` |  | Pass |
| 330 | `UploadServiceImplTest.accountThatIsNotConnectedIsAConflictAndNothingIsSaved` |  | Pass |
| 331 | `UploadServiceImplTest.unknownAccountIsNotFoundAndNothingIsSaved` |  | Pass |
| 332 | `UploadServiceImplTest.getBeforeThePlatformReturnedAnythingHasNoResult` |  | Pass |
| 333 | `UploadServiceImplTest.acceptedRequestIsSavedAsAcceptedAndNothingIsSentToThePlatform` |  | Pass |
| 334 | `UploadServiceImplTest.getReturnsTheRowWithPostIdAndPermalinkFromThePlatformsTable` |  | Pass |
| 335 | `UploadWorkerTest.platform5xxIsRetriedWithTheDelayOfItsAttemptNumber` |  | Pass |
| 336 | `UploadWorkerTest.sweepAsksForAsManyUploadsAsThereAreFreeSlots` |  | Pass |
| 337 | `UploadWorkerTest.slotIsFreedWhenTheStepEnds` |  | Pass |
| 338 | `UploadWorkerTest.sweepClaimsNothingWhileEverySlotIsBusy` |  | Pass |
| 339 | `UploadWorkerTest.missingAccountFailsTheUploadWithoutCallingThePlatform` |  | Pass |
| 340 | `UploadWorkerTest.failureToSaveTheResultDoesNotEscapeTheWorker` |  | Pass |
| 341 | `UploadWorkerTest.stepIsGivenTheContextOfTheUploadsAccount` |  | Pass |
| 342 | `UploadWorkerTest.eachStatusRunsTheStepOfItsPlatformAndSavesTheNewStatus` |  | Pass |
| 343 | `UploadWorkerTest.unexpectedExceptionFailsWithAFixedMessageAndNoInternalDetail` |  | Pass |
| 344 | `UploadWorkerTest.sixthFailureInARowEndsFailed` |  | Pass |
| 345 | `UploadWorkerTest.progressResetsTheCountOfFailuresInARow` |  | Pass |
| 346 | `UploadWorkerTest.timeoutLeavesTheRowRetryableWithTheFirstDelay` |  | Pass |
| 347 | `UploadWorkerTest.invalidRequestFromAStepFailsWithItsMessage` |  | Pass |
| 348 | `UploadWorkerTest.platformWithoutAnUploaderFailsTheUpload` |  | Pass |
| 349 | `UploadWorkerTest.uploadClaimedBeyondTheSlotLimitIsHandedBackUnrunAndUnchanged` |  | Pass |
| 350 | `UploadWorkerTest.platform4xxFailsAtOnceWithoutRetry` |  | Pass |
| 351 | `YouTubePostServiceImplTest.getOfAVideoYouTubeDoesNotHaveIsNotFound` |  | Pass |
| 352 | `YouTubePostServiceImplTest.changeCallsYouTubeWithTheIdFromThePathTheBodyAndTheAccountsToken` |  | Pass |
| 353 | `YouTubePostServiceImplTest.postServiceHasNoWayToCreateAnUploadRow` |  | Pass |
| 354 | `YouTubePostServiceImplTest.listCallsYouTubeWithTheAccountsToken` |  | Pass |
| 355 | `YouTubePostServiceImplTest.getCallsYouTubeWithTheVideoIdAndTheAccountsToken` |  | Pass |
| 356 | `YouTubePostServiceImplTest.deleteCallsYouTubeWithTheVideoIdAndTheAccountsToken` |  | Pass |
| 357 | `YouTubeRequestValidatorTest.everyOtherPostTypeIsRejected` |  | Pass |
| 358 | `YouTubeRequestValidatorTest.videoUrlMustBeHttps` |  | Pass |
| 359 | `YouTubeRequestValidatorTest.videoUrlIsRequired` |  | Pass |
| 360 | `YouTubeRequestValidatorTest.validatorBelongsToYouTube` |  | Pass |
| 361 | `YouTubeRequestValidatorTest.privacyLeftOutIsAllowed` |  | Pass |
| 362 | `YouTubeRequestValidatorTest.thumbnailUrlMustBeHttpsWhenGiven` |  | Pass |
| 363 | `YouTubeUploaderTest.emptyVideoFileIsRejectedBeforeAnythingIsSentToYouTube` |  | Pass |
| 364 | `YouTubeUploaderTest.succeededProcessingMovesToTheCoverStep` |  | Pass |
| 365 | `YouTubeUploaderTest.coverIsNotSetBeforeYouTubeSaysSucceeded` |  | Pass |
| 366 | `YouTubeUploaderTest.withACoverTheUploadWaitsForProcessingBeforeFinishing` |  | Pass |
| 367 | `YouTubeUploaderTest.sendResumesFromTheByteYouTubeReportsNotFromWhatWeSentLast` |  | Pass |
| 368 | `YouTubeUploaderTest.notifySubscribersDefaultsToFalse` |  | Pass |
| 369 | `YouTubeUploaderTest.startSendsOnlyTheCallersFieldsWithoutOurTwoLinksAndTheNotifyFlag` |  | Pass |
| 370 | `YouTubeUploaderTest.resultIsEmptyWhenNothingWasSaved` |  | Pass |
| 371 | `YouTubeUploaderTest.finishedUploadAnsweredAgainGivesTheSameVideoWithoutSendingBytes` |  | Pass |
| 372 | `YouTubeUploaderTest.lastPieceEndsAtTheLastByteOfTheFile` |  | Pass |
| 373 | `YouTubeUploaderTest.failedProcessingFailsTheUploadWithYouTubesReason` |  | Pass |
| 374 | `YouTubeUploaderTest.coverFailureKeepsThePostIdOfTheUploadedVideo` |  | Pass |
| 375 | `YouTubeUploaderTest.coverIsSetFromTheWholeCoverFileAfterProcessingSucceeded` |  | Pass |
| 376 | `YouTubeUploaderTest.firstPieceIsOneChunkFromByteZero` |  | Pass |

## Unit tests, module rest

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 377 | `ApiErrorsTest.validationErrorNamesTheFieldByTheCallersJsonName` |  | Pass |
| 378 | `ApiErrorsTest.unknownPlatformInThePathIsBadRequestListingTheSupportedOnes` |  | Pass |
| 379 | `ApiErrorsTest.validationErrorOfANestedListItemUsesTheJsonNamesAlongTheWholePath` |  | Pass |
| 380 | `ApiErrorsTest.invalidRequestIsBadRequest` |  | Pass |
| 381 | `ApiErrorsTest.unexpectedErrorMessageIsTheSameForEveryException` |  | Pass |
| 382 | `ApiErrorsTest.platformFailureIsBadGatewayWithSourceAndPlatformStatus` |  | Pass |
| 383 | `ApiErrorsTest.platformTimeoutIsBadGatewayWithNetworkSource` |  | Pass |
| 384 | `ApiErrorsTest.unavailablePlatformIsServiceUnavailable` |  | Pass |
| 385 | `ApiErrorsTest.unexpectedErrorIsInternalServerErrorWithTheFixedMessageOnly` |  | Pass |
| 386 | `ApiErrorsTest.jsonNamesKeepsTheJavaNameWhenThereIsNoJsonName` |  | Pass |
| 387 | `ApiErrorsTest.otherTypeMismatchKeepsSpringsOwnBadRequest` |  | Pass |
| 388 | `ApiErrorsTest.notFoundIsNotFound` |  | Pass |
| 389 | `ApiErrorsTest.conflictIsConflict` |  | Pass |
| 390 | `ApiKeyAuthenticatorTest.applicationDoesNotStartWithABlankConfiguredKey` |  | Pass |
| 391 | `ApiKeyAuthenticatorTest.missingKeyIsRejected` |  | Pass |
| 392 | `ApiKeyAuthenticatorTest.wrongKeyIsRejected` |  | Pass |
| 393 | `ApiKeyAuthenticatorTest.keyThatOnlyStartsLikeTheRightOneIsRejected` |  | Pass |
| 394 | `ApiKeyAuthenticatorTest.rightKeyIsAccepted` |  | Pass |
| 395 | `ApiKeyAuthenticatorTest.emptyKeyIsRejected` |  | Pass |
| 396 | `AuthFilterTest.rightKeyAndOpenPathsPass` |  | Pass |
| 397 | `AuthFilterTest.wrongOrMissingKeyNeverReachesTheChain` |  | Pass |

## API tests still to write

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 398 | `uploads › the same retry and 4xx rules on YouTube and LinkedIn` | 5xx twice then success, 5xx six times FAILED, 4xx FAILED at once: on YouTube (start, piece) and LinkedIn (init, post) | Pass |
| 399 | `uploads › idle pooled connection closed by the server` | A connection the server closed while idle is replaced before use (local socket server) | Pass |
| 400 | `uploads › Instagram get of an unknown id` | The platform's own status and message come back (400) | Pass |
| 401 | `uploads › file on LocalStack` | Image 4.14.0, no token needed | Pass |
| 402 | `uploads › a real 100 MB file` | Run with LocalStack | Pass |

## Unit tests still to write

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 403 | `UploadWorker structural` | The worker knows no platform (no platform import) | Pass |
| 404 | `HttpClientConfig one pool` | One pool behind both RestClients (private wiring) | Pass |

## Multi-replica and kill tests (run.sh postgres --replicas 3)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 405 | `replicas › 100 uploads at once` | All PUBLISHED, each post seen once; 70 LinkedIn, 20 Instagram, 10 YouTube; all done in 10.5 s | Pass |
| 406 | `replicas › 1,000 uploads` | All PUBLISHED, exactly once; 900 LinkedIn on 100 accounts, 60 Instagram, 40 YouTube; accepted in 0.9 s, all done in 39 s | Pass |
| 407 | `replicas › kill during a file send` | Another replica resumes; one video; SHA-256 matches | Pass |
| 408 | `replicas › kill after Instagram publish (complete-then-hold)` | No second post; PUBLISHED with empty post_id | Pass |
| 409 | `replicas › kill after LinkedIn publish` | FAILED with the interrupted message; one post | Pass |
| 410 | `replicas › kill on YouTube's last piece` | Same video; one video | Pass |
| 411 | `replicas › all replicas stopped, then started` | Every upload carries on; 6 of 12 done at the stop, the rest 30 s after the start | Pass |
| 412 | `replicas › two uploads for one account` | One step at a time; the 1,000 case also checks it for every account | Pass |
| 413 | `replicas › kill while holding a row` | Taken only after the hold ends (6.3 s after the kill, hold 6 s) | Pass |
| 414 | `replicas › a long step on one replica` | Hold extended; no other replica takes the row; 100 MB sent once, SHA-256 matches | Pass |
| 426 | `UploadRepositoryImplTest.twoReplicasClaimingTwoRowsOfOneAccountAtOnceTakeOnlyOne` | Found by the 1,000 case: two replicas could each claim a row of one account | Pass |

## Database variants (same API suite)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 415 | `api suite on PostgreSQL` | run.sh postgresql: the whole API suite | Pass |
| 416 | `api suite on MySQL` | run.sh mysql: the whole API suite | Pass |

## MCP tests (docs/mcp.md)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 417 | `mcp/protocol.feature › 24 tools` | With every platform registered `tools/list` has the 24 tools, each with its text, fields and annotations | Pass |
| 418 | `mcp/protocol.feature › no key` | No key or a wrong key is 401 on `/mcp` and `/mcp/{platform}` (4 cases) | Pass |
| 419 | `mcp/calls.feature › post tools` | One post tool per platform reaches PUBLISHED on the mock and is the same upload as through REST | Pass |
| 420 | `mcp/calls.feature › errors` | An EXPIRED account is 409, another platform's account 400, a missing field 400, a platform refusal keeps its status (6 + 4 cases) | Pass |
| 421 | `mcp › unit tests` | Each tool builds the same body as the REST call and calls the same service | Pass |

## Manual checks before a release

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 422 | `one real upload to YouTube` | 2026-12-21: private 30 s clip and the 2.6 GB file, both `PUBLISHED`, read back as private, then deleted through the API | Pass |
| 423 | `one real upload to LinkedIn` | Done by hand by the owner, after QA passes | TBD |
| 424 | `one real upload to Instagram` | 2026-12-21: image, reel and 3-image carousel `PUBLISHED`; the 2.6 GB 4K HEVC file as a reel is refused by Instagram with code 2207076, so a very large file is not accepted. The owner deletes the three posts in the app | Pass |
| 425 | `UI against the real backend` | Uploads, Accounts, Developers pages and the phone layout looked at in a browser | Pending |

## Very large file (2.6 GB, BIG_FILE)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 427 | `big › YouTube` | 78 pieces in order, 5xx and 4xx on the middle piece, dropped connection resumes from YouTube's byte, hung answers time out; SHA-256 intact (6 cases) | Pass |
| 428 | `big › LinkedIn` | 623 parts with ETags, one finalize, one post; 5xx, 4xx, dropped and hung part; 503 on the post call is FAILED with one post call (6 cases) | Pass |
| 429 | `big › Instagram` | Over the limit is FAILED with nothing published; 5xx, 4xx, hung status check, broken download (6 cases) | Pass |
| 430 | `EntityColumnsTest` | Every long-text column carries the long length (MySQL sizes text from length) | Pass |
| 431 | `StructureTest` | The worker knows no platform; one connection pool | Pass |
| 432 | `retry-platforms` | The retry and 4xx rules on YouTube and LinkedIn (8 cases) | Pass |

## MCP tests, continued

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 433 | `McpProtocolTest` | Version negotiation, notifications, ping, unknown method, which tools show, `extra`, YouTube `notifySubscribers`, update and delete, paging limits, every error kind (17 cases) | Pass |
| 434 | `McpControllerTest` | JSON or event-stream `Accept`, 202 for a notification, parse error, batch, `GET` and `DELETE` are 405, platform path in any case, unknown or unregistered platform is 404 (8 cases) | Pass |
| 435 | `ToolCatalogTest` | 24 tools, names follow `<platform>_<action>`, every description is the one in `docs/mcp.md`, every field described, every tool but `list_accounts` needs `account_id`, hints (5 cases) | Pass |
| 436 | `AuthFilterTest › mcp` | `/mcp` and `/mcp/{platform}` need the key; `/mcpx` is not covered | Pass |
| 437 | `mcp/protocol.feature` | initialize, notification, no stream, ping, parse error, only registered or enabled platforms have tools, the platform endpoint has the common tools and that platform's only, a tool that is not offered cannot be called (15 cases) | Pass |
| 438 | `mcp/calls.feature` | Accounts, Instagram reel, image, story, carousel, list and get, YouTube upload in pieces, list, get, change, delete and a second delete (404), LinkedIn text, images, poll, reshare, get, change, delete (15 cases) | Pass |
| 439 | `real MCP client` | Claude Code's own MCP client against the image: initialize, `tools/list` (3, then 8 once YouTube is registered), `/mcp/youtube` lists 8, a tool call, an error answered as `isError` | Pass |
