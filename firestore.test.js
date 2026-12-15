'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-no-project';
const DATABASE_ID = 'ai-studio-android-royal29-b1ada517-408b-404b-8be2-905925074067';

let testEnv;

const fixedPastTs = new Date(Date.now() - 5000);
function serverTs() {
  return fixedPastTs;
}

function validLeaderboardData(db, uid, overrides = {}) {
  return {
    userId: uid,
    displayName: 'Player ' + uid,
    avatarId: 'preset_jack',
    matchesPlayed: 1,
    matchesWon: 1,
    totalMatchPoints: 6,
    highestBidWon: 24,
    rating: 1025,
    createdAt: serverTs(db),
    updatedAt: serverTs(db),
    ...overrides
  };
}

function validRoomData(db, roomCode, hostUid, overrides = {}) {
  return {
    roomCode,
    hostId: hostUid,
    hostName: 'Host Alice',
    ruleSetName: 'EXPANDED_32',
    targetMatchPoints: 6,
    pairBonusEnabled: true,
    maxPlayers: 6,
    status: 'WAITING',
    publicRoom: true,
    memberUids: [hostUid],
    seatUids: [hostUid],
    seatNames: ['Host Alice'],
    seatAvatars: ['preset_jack'],
    roundNumber: 0,
    dealerSeat: 0,
    phaseName: 'BIDDING_PHASE_1',
    currentTurnSeat: 1,
    highestBid: 0,
    highestBidderSeat: -1,
    bidMultiplier: 1,
    trumpRevealed: false,
    revealedTrumpCode: '',
    tricksCompleted: 0,
    teamAPoints: 0,
    teamBPoints: 0,
    teamAMatchScore: 0,
    teamBMatchScore: 0,
    lastTrickWinnerSeat: -1,
    trickPendingResolution: false,
    winningTeam: -1,
    statusMessage: 'Waiting for players...',
    seatLabels: ['Host'],
    seatCardCounts: [0],
    currentTrickEntries: [],
    createdAt: serverTs(db),
    updatedAt: serverTs(db),
    ...overrides
  };
}

test.before(async () => {
  const rules = fs.readFileSync('firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules,
      host: '127.0.0.1',
      port: 8085
    }
  });
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('unauthenticated requests are denied across all collections', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection('leaderboard').doc('alice').get());
  await assertFails(unauthDb.collection('leaderboard').doc('alice').set(validLeaderboardData(unauthDb, 'alice')));
  await assertFails(unauthDb.collection('online_rooms').doc('ROOM29').get());
  await assertFails(unauthDb.collection('online_rooms').doc('ROOM29').set(validRoomData(unauthDb, 'ROOM29', 'alice')));
  await assertFails(unauthDb.collection('online_rooms').doc('ROOM29').collection('seat_hands').doc('alice').get());
});

test('leaderboard: owner CRUD, query, anti-tamper, and bounds enforcement', async () => {
  const aliceDb = testEnv.authenticatedContext('alice').firestore();
  const bobDb = testEnv.authenticatedContext('bob').firestore();

  // Owner creates valid entry
  await assertSucceeds(
    aliceDb.collection('leaderboard').doc('alice').set(validLeaderboardData(aliceDb, 'alice'))
  );

  // Cross-user write rejected
  await assertFails(
    bobDb.collection('leaderboard').doc('alice').set(validLeaderboardData(bobDb, 'alice'))
  );

  // Ghost field rejected
  await assertFails(
    bobDb.collection('leaderboard').doc('bob').set(
      validLeaderboardData(bobDb, 'bob', { adminFlag: true })
    )
  );

  // Oversized name rejected
  await assertFails(
    bobDb.collection('leaderboard').doc('bob').set(
      validLeaderboardData(bobDb, 'bob', { displayName: 'X'.repeat(45) })
    )
  );

  // Out-of-bounds bid rejected (> 32)
  await assertFails(
    bobDb.collection('leaderboard').doc('bob').set(
      validLeaderboardData(bobDb, 'bob', { highestBidWon: 35 })
    )
  );

  // Oversized or invalid avatarId rejected
  await assertFails(
    bobDb.collection('leaderboard').doc('bob').set(
      validLeaderboardData(bobDb, 'bob', { avatarId: 'bad avatar id with spaces!!' })
    )
  );

  // Valid update by owner succeeds (including updating avatarId)
  await assertSucceeds(
    aliceDb.collection('leaderboard').doc('alice').update({
      avatarId: 'gen_2_4_1_3_0',
      matchesPlayed: 2,
      matchesWon: 2,
      totalMatchPoints: 12,
      highestBidWon: 26,
      rating: 1050,
      updatedAt: serverTs(aliceDb)
    })
  );

  // Stat regression rejected
  await assertFails(
    aliceDb.collection('leaderboard').doc('alice').update({
      matchesPlayed: 1,
      updatedAt: serverTs(aliceDb)
    })
  );

  // Signed-in user can list leaderboard ordered by rating
  const listSnap = await assertSucceeds(
    bobDb.collection('leaderboard').orderBy('rating', 'desc').limit(20).get()
  );
  assert.equal(listSnap.size, 1);
});

test('online_rooms: create, guest join, queries, host sync, and terminal lock', async () => {
  const aliceDb = testEnv.authenticatedContext('alice').firestore();
  const bobDb = testEnv.authenticatedContext('bob').firestore();
  const charlieDb = testEnv.authenticatedContext('charlie').firestore();

  // Spoofed hostId rejected
  await assertFails(
    bobDb.collection('online_rooms').doc('R32ABC').set(validRoomData(bobDb, 'R32ABC', 'alice'))
  );

  // Host creates valid WAITING room
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R32ABC').set(validRoomData(aliceDb, 'R32ABC', 'alice'))
  );

  // Public waiting rooms query works; unfiltered list fails
  const publicSnap = await assertSucceeds(
    bobDb.collection('online_rooms')
      .where('publicRoom', '==', true)
      .where('status', '==', 'WAITING')
      .get()
  );
  assert.equal(publicSnap.size, 1);
  await assertFails(bobDb.collection('online_rooms').get());

  // Guest joins WAITING room validly with avatarId
  await assertSucceeds(
    bobDb.collection('online_rooms').doc('R32ABC').update({
      memberUids: ['alice', 'bob'],
      seatUids: ['alice', 'bob'],
      seatNames: ['Host Alice', 'Bob'],
      seatAvatars: ['preset_jack', 'gen_4_1_2_0_1'],
      seatLabels: ['Host', 'Joined'],
      updatedAt: serverTs(bobDb)
    })
  );

  // Waiting member updates own avatar in room
  await assertSucceeds(
    bobDb.collection('online_rooms').doc('R32ABC').update({
      seatNames: ['Host Alice', 'Bob'],
      seatAvatars: ['preset_jack', 'preset_spade'],
      updatedAt: serverTs(bobDb)
    })
  );

  // Guest cannot alter targetMatchPoints when joining
  await assertFails(
    charlieDb.collection('online_rooms').doc('R32ABC').update({
      memberUids: ['alice', 'bob', 'charlie'],
      seatUids: ['alice', 'bob', 'charlie'],
      seatNames: ['Host Alice', 'Bob', 'Charlie'],
      seatAvatars: ['preset_jack', 'preset_spade', 'preset_king'],
      seatLabels: ['Host', 'Joined', 'Joined'],
      targetMatchPoints: 10,
      updatedAt: serverTs(charlieDb)
    })
  );

  // Member query succeeds for bob
  const myRoomsSnap = await assertSucceeds(
    bobDb.collection('online_rooms')
      .where('memberUids', 'array-contains', 'bob')
      .get()
  );
  assert.equal(myRoomsSnap.size, 1);

  // Host starts game (WAITING -> PLAYING)
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R32ABC').update({
      status: 'PLAYING',
      roundNumber: 1,
      seatAvatars: ['preset_jack', 'preset_spade', 'preset_king', 'preset_diamond', 'preset_club', 'preset_wanderer'],
      seatCardCounts: [4, 4, 4, 4, 4, 4],
      seatLabels: ['', '', '', '', '', ''],
      statusMessage: 'Round 1: Phase 1 Deal (4 cards). Bid for trump!',
      updatedAt: serverTs(aliceDb)
    })
  );

  // Host transitions PLAYING -> FINISHED, then terminal-state lock blocks any further edit
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R32ABC').update({
      status: 'FINISHED',
      winningTeam: 0,
      teamAMatchScore: 6,
      updatedAt: serverTs(aliceDb)
    })
  );
  await assertFails(
    aliceDb.collection('online_rooms').doc('R32ABC').update({
      teamAMatchScore: 8,
      updatedAt: serverTs(aliceDb)
    })
  );
});

test('seat_hands and actions: private hand isolation & guest action queue', async () => {
  const aliceDb = testEnv.authenticatedContext('alice').firestore();
  const bobDb = testEnv.authenticatedContext('bob').firestore();
  const charlieDb = testEnv.authenticatedContext('charlie').firestore();

  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R29XYZ').set(
      validRoomData(aliceDb, 'R29XYZ', 'alice', {
        ruleSetName: 'STANDARD_29',
        maxPlayers: 4
      })
    )
  );

  // Bob joins while WAITING
  await assertSucceeds(
    bobDb.collection('online_rooms').doc('R29XYZ').update({
      memberUids: ['alice', 'bob'],
      seatUids: ['alice', 'bob'],
      seatNames: ['Host Alice', 'Bob'],
      seatAvatars: ['preset_jack', 'preset_queen'],
      seatLabels: ['Host', 'Joined'],
      updatedAt: serverTs(bobDb)
    })
  );

  // Host starts room
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R29XYZ').update({
      status: 'PLAYING',
      roundNumber: 1,
      seatAvatars: ['preset_jack', 'preset_queen', 'preset_king', 'preset_diamond'],
      seatCardCounts: [4, 4, 4, 4],
      seatLabels: ['', '', '', ''],
      updatedAt: serverTs(aliceDb)
    })
  );

  // Host writes private hands for alice and bob
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R29XYZ').collection('seat_hands').doc('alice').set({
      hostId: 'alice',
      seatUid: 'alice',
      cardIds: ['J_S', '9_S', 'A_H', '10_D'],
      hiddenTrumpCode: 'S',
      updatedAt: serverTs(aliceDb)
    })
  );
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R29XYZ').collection('seat_hands').doc('bob').set({
      hostId: 'alice',
      seatUid: 'bob',
      cardIds: ['J_H', '9_C', 'K_S', '7_D'],
      hiddenTrumpCode: '',
      updatedAt: serverTs(aliceDb)
    })
  );

  // Bob can read own hand, CANNOT read Alice's hand, CANNOT overwrite own hand
  await assertSucceeds(bobDb.collection('online_rooms').doc('R29XYZ').collection('seat_hands').doc('bob').get());
  await assertFails(bobDb.collection('online_rooms').doc('R29XYZ').collection('seat_hands').doc('alice').get());
  await assertFails(
    bobDb.collection('online_rooms').doc('R29XYZ').collection('seat_hands').doc('bob').set({
      hostId: 'alice',
      seatUid: 'bob',
      cardIds: ['J_S'],
      hiddenTrumpCode: 'S',
      updatedAt: serverTs(bobDb)
    })
  );

  // Bob submits valid BID action; non-member Charlie fails
  await assertSucceeds(
    bobDb.collection('online_rooms').doc('R29XYZ').collection('actions').doc('act1').set({
      senderUid: 'bob',
      hostId: 'alice',
      memberUids: ['alice', 'bob'],
      seatIndex: 1,
      actionType: 'BID',
      intValue: 18,
      stringValue: '',
      createdAt: serverTs(bobDb)
    })
  );
  await assertFails(
    charlieDb.collection('online_rooms').doc('R29XYZ').collection('actions').doc('act2').set({
      senderUid: 'charlie',
      hostId: 'alice',
      memberUids: ['alice', 'bob'],
      seatIndex: 2,
      actionType: 'BID',
      intValue: 19,
      stringValue: '',
      createdAt: serverTs(charlieDb)
    })
  );

  // Action updates denied; host can list & delete processed action; bob cannot list host's queue
  await assertFails(
    bobDb.collection('online_rooms').doc('R29XYZ').collection('actions').doc('act1').update({ intValue: 20 })
  );
  await assertFails(
    bobDb.collection('online_rooms').doc('R29XYZ').collection('actions').where('hostId', '==', 'alice').get()
  );
  const actionsSnap = await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R29XYZ').collection('actions').where('hostId', '==', 'alice').get()
  );
  assert.equal(actionsSnap.size, 1);
  await assertSucceeds(
    aliceDb.collection('online_rooms').doc('R29XYZ').collection('actions').doc('act1').delete()
  );
});
