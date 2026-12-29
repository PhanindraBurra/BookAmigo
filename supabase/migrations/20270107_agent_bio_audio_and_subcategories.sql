-- BookAmigo Additive Migration: Agent Voice Bio Audio + Document-Based Sub-Category Clusters
-- Safe & idempotent: adds optional voice bio columns, private audio bucket, and populates
-- cluster labels on existing unclustered catalog services using BookAmigo documents.

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "bioAudioPath" text,
  ADD COLUMN IF NOT EXISTS "bioAudioLanguage" text;

INSERT INTO storage.buckets (id, name, public, allowed_mime_types, file_size_limit)
VALUES (
  'agent-voice-bios',
  'agent-voice-bios',
  false,
  ARRAY[
    'audio/mp4',
    'audio/m4a',
    'audio/x-m4a',
    'audio/mpeg',
    'audio/aac',
    'audio/amr',
    'audio/3gpp',
    'audio/wav',
    'audio/webm'
  ],
  5242880
)
ON CONFLICT (id) DO UPDATE
SET
  allowed_mime_types = EXCLUDED.allowed_mime_types,
  file_size_limit = EXCLUDED.file_size_limit;

-- Assign document-derived sub-category clusters where missing across remaining categories
UPDATE public."Service" SET cluster = 'Daily Meal Prep' WHERE id = '192d38407c26442e8e75b4f933302ff8' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Diet & Tiffin Prep' WHERE id = 'f9e9d66a2e134d659e0a3407739804ee' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Event & Festival Cooking' WHERE id = '6c5d26eb74384ef3a6d82e27b7f48a92' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Mobility & Routine Care' WHERE id = '71b29cd4159d4f88b82d83cb211884d9' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Companionship & Support' WHERE id = '80f691f44d19496abcec5b2910e87212' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Full Personal Care' WHERE id = '1bab7b30c09648c3a45fdd24cefa665d' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Hourly Childcare' WHERE id = 'e1e75a73be284ff3b84e5d1c4cc5c64f' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Full-Day Care' WHERE id = 'a407ad2311a44494b142689e9739573e' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Event Babysitting' WHERE id = '5d966a3bb2e042948f2dab00248b9309' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Furniture Assembly' WHERE id = 'b87b1d4122644559b54dfab7d1745efc' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Drilling & Mounting' WHERE id = '83220c4c2f374d23b7ac4da544cca768' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Minor Repairs' WHERE id = '927d34da8cb845da8c22a4b242b2e912' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Plant & Lawn Care' WHERE id = '3ab7b87de8ff47a58d38f93a1c14b898' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Pruning & Cleaning' WHERE id = '5ad9972743f04c4c89740e058a3604c5' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Balcony & Terrace Garden' WHERE id = '6e95595845f3470382ef6134793813fb' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Laptop & PC Repair' WHERE id = '5ac2c3e6de944c75922caba517f8ebd9' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Software & OS Setup' WHERE id = 'ae171bb2f1bb4c3c978b74f6a3887de4' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Wi-Fi & Smart Devices' WHERE id = '1ed61c3b6bb847a7aa76af3aac1c216a' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Local Commutes' WHERE id = 'f6c34f57759040a388fd603d7f97f3e5' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Daily Commutes' WHERE id = '667ddd00ee1d44d19d77d23dd730bd80' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Outstation Trips' WHERE id = 'ef8701775da54efa9f5a9fe822bea98d' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Daily Rentals' WHERE id = 'edcf5b25b29b421c895bbb10a0615bd4' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Business Travel' WHERE id = '77e470db6dcd44729dd0ec864146df71' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Family & Outstation SUVs' WHERE id = 'd08d5572a5f844588f5318c9c7a83d89' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Packing & Loading' WHERE id = '38e2585f732444fa950d563eb7003e83' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Local Home Shifting' WHERE id = 'bd8ce987fc4a41de8ea0dac87b1f6589' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Full Relocation' WHERE id = '1e3ae14580ce4f4e8ce6bbfa28818dc6' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'School Subjects' WHERE id = '4d5e95cf275f4a5da8e997cbc740dc43' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Exam Preparation' WHERE id = 'ac30e4e23a294a4fa97d7e6eddb9b6a7' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Skill & Language Coaching' WHERE id = '24d0f23dd8bd40238919ac28ca5e83d9' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Home Workouts' WHERE id = '26317b8e3abc405589c651142ce0b4cc' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Strength Training' WHERE id = '1a06091889424b40a4245d7503fe256d' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Weight & Yoga' WHERE id = '11eb27ea5f484564a9aefbf6bbbed7ea' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Wash & Fold' WHERE id = '469391bf89fa4d80b409d6bafd0c6a0f' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Steam Ironing' WHERE id = '45500c0d9b49457795b1925ca8d9d6e9' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Delicate & Dry Cleaning' WHERE id = '171fa61642cf4000940a381cdba8a530' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Classic & Silk Saree' WHERE id = '403e3225e4c44dd8a80cff294f3eed0c' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Bridal Saree Draping' WHERE id = '015e174afd084e3fb034e311c59c5cab' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Party & Lehenga Style' WHERE id = 'bd03cedf1ddb42a1bcf638515db65d6c' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Bridal Makeup' WHERE id = '1e96f6d574744ca08ddaecd325ed9e6a' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Engagement & Reception' WHERE id = '9b1f6b49663c4a20ba99a34429f51f3d' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Party & Family Makeup' WHERE id = 'fe1347ec8c254f258e6be26d10b99b88' AND coalesce(cluster, '') = '';

UPDATE public."Service" SET cluster = 'Home & Birthday Decor' WHERE id = '3c5a0d27277f41c082123f35d61b70e7' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Engagement Backdrops' WHERE id = '1df23479e8a84a84bb425f7d0a4889fa' AND coalesce(cluster, '') = '';
UPDATE public."Service" SET cluster = 'Wedding & Event Florals' WHERE id = '1c36a1fad79f4980bffdfa24bc4c5907' AND coalesce(cluster, '') = '';
